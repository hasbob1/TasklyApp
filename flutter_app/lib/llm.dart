import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:http/http.dart' as http;

import 'gemini_key.dart';

class LlmException implements Exception {
  LlmException(this.message, [this.status, this.model]);
  final String message;
  final int? status;
  final String? model;
  @override
  String toString() => model == null ? message : '$message\n[النموذج: $model]';
}

String errorDetail(String body) {
  try {
    final decoded = jsonDecode(body);
    final root = decoded is List ? decoded.first : decoded;
    final message = root['error']?['message'];
    if (message is String && message.isNotEmpty) return message.length > 220 ? message.substring(0, 220) : message;
  } catch (_) {}
  return body.length > 220 ? body.substring(0, 220) : body;
}

String friendlyHttpError(int status, String body) {
  final detail = errorDetail(body);
  if (status == 401) return 'رفض المزود المفتاح (401). $detail';
  if (status == 403) return 'رفض المزود الطلب (403): صلاحية المفتاح أو المنطقة أو النموذج. $detail';
  if (status == 404) return 'لم يتم العثور على نموذج صالح. $detail';
  if (status == 429) return 'تجاوزت حد الاستخدام أو الرصيد منتهٍ. $detail';
  return 'رفض الخادم الطلب. $detail';
}

const _base = 'https://generativelanguage.googleapis.com/v1beta';
const _localId = 'local_';

List<String> rankModels(List<String> names) {
  final flash = names.where((n) => n.startsWith('gemini') && n.contains('flash') && !RegExp(r'image|tts|audio|live').hasMatch(n)).toList();
  final preferred = [
    for (final p in [r'^gemini-flash-latest$', r'^gemini-[\d.]+-flash$', r'^gemini-[\d.]+-flash-lite$'])
      ...(flash.where(RegExp(p).hasMatch).toList()..sort((a, b) => b.compareTo(a))).take(2),
  ];
  return {...preferred, ...flash}.take(6).toList();
}

Map<String, dynamic> geminiRequest(String system, List<Map<String, dynamic>> messages, List<Map<String, dynamic>> tools) {
  final toolNames = <String, String>{};
  final contents = <Map<String, dynamic>>[];
  for (final m in messages) {
    final content = m['content'];
    final parts = <dynamic>[];
    if (content is String) {
      parts.add({'text': content});
    } else {
      for (final b in (content as List).cast<Map<String, dynamic>>()) {
        if (b['type'] == 'tool_result') {
          final id = b['tool_use_id'] as String;
          parts.add({
            'functionResponse': {
              if (!id.startsWith(_localId)) 'id': id,
              'name': toolNames[id] ?? '',
              'response': {'result': b['content']},
            },
          });
        } else {
          if (b['type'] == 'tool_use') toolNames[b['id'] as String] = b['name'] as String;
          parts.add(b['part'] ?? {'text': b['text'] ?? ''});
        }
      }
    }
    if (parts.isNotEmpty) contents.add({'role': m['role'] == 'assistant' ? 'model' : 'user', 'parts': parts});
  }
  return {
    'contents': contents,
    if (system.trim().isNotEmpty)
      'system_instruction': {
        'parts': [
          {'text': system}
        ]
      },
    if (tools.isNotEmpty)
      'tools': [
        {
          'functionDeclarations': [
            for (final t in tools) {'name': t['name'], 'description': t['description'], 'parametersJsonSchema': t['input_schema']},
          ]
        }
      ],
  };
}

Map<String, dynamic> parseGemini(Map<String, dynamic> response) {
  final candidates = response['candidates'] as List?;
  final parts = (candidates == null || candidates.isEmpty ? null : candidates.first['content']?['parts'] as List?) ?? [];
  final blocks = <Map<String, dynamic>>[];
  for (var i = 0; i < parts.length; i++) {
    final part = parts[i] as Map<String, dynamic>;
    final call = part['functionCall'] as Map<String, dynamic>?;
    if (call != null) {
      blocks.add({
        'type': 'tool_use',
        'id': call['id'] ?? '$_localId${i}_${DateTime.now().microsecondsSinceEpoch}',
        'name': call['name'],
        'input': Map<String, dynamic>.from(call['args'] as Map? ?? {}),
        'part': part,
      });
    } else if (part['text'] != null && part['thought'] != true) {
      blocks.add({'type': 'text', 'text': part['text'], 'part': part});
    }
  }
  return {'content': blocks};
}

class _HttpFailure extends LlmException {
  _HttpFailure(this.status, String body) : super(friendlyHttpError(status, body));
  final int status;
  bool get canRetry => const [400, 403, 404, 429].contains(status) || status >= 500;
}

class LlmRouter {
  LlmRouter({http.Client? client, this.apiKey = geminiApiKey}) : _client = client ?? http.Client();
  final http.Client _client;
  final String apiKey;

  static String lastModel = '';

  Future<Map<String, dynamic>> _send(Future<http.Response> request) async {
    final http.Response response;
    try {
      response = await request.timeout(const Duration(seconds: 90));
    } on SocketException {
      throw LlmException('تعذر الاتصال بالخادم، تأكد من الإنترنت');
    } on TimeoutException {
      throw LlmException('انتهت مهلة الاتصال بالخادم');
    } on http.ClientException {
      throw LlmException('تعذر الاتصال بالخادم، تأكد من الإنترنت');
    }
    final text = utf8.decode(response.bodyBytes);
    if (response.statusCode < 200 || response.statusCode > 299) throw _HttpFailure(response.statusCode, text);
    return jsonDecode(text) as Map<String, dynamic>;
  }

  Future<Map<String, dynamic>> complete(
    String system,
    List<Map<String, dynamic>> messages,
    List<Map<String, dynamic>> tools,
  ) async {
    final key = apiKey.trim();
    if (key.isEmpty || key.startsWith('PASTE_')) throw LlmException('مفتاح Gemini غير مضاف في ملف gemini_key.dart');
    final headers = {'x-goog-api-key': key, 'content-type': 'application/json'};
    final body = jsonEncode(geminiRequest(system, messages, tools));

    final cached = lastModel;
    var candidates = [cached];
    if (cached.isEmpty) {
      final listed = await _send(_client.get(Uri.parse('$_base/models?pageSize=1000'), headers: headers));
      candidates = rankModels([
        for (final m in listed['models'] as List)
          if ((m['supportedGenerationMethods'] as List? ?? []).contains('generateContent'))
            (m['name'] as String).replaceFirst('models/', ''),
      ]);
    }
    LlmException? failure;
    for (final model in candidates) {
      try {
        final json = await _send(_client.post(Uri.parse('$_base/models/$model:generateContent'), headers: headers, body: body));
        lastModel = model;
        return parseGemini(json);
      } on _HttpFailure catch (e) {
        lastModel = '';
        if (!e.canRetry) rethrow;
        failure = e;
      }
    }
    if (cached.isNotEmpty) return complete(system, messages, tools);
    throw failure ?? LlmException('لا يوجد نموذج Gemini متاح لهذا المفتاح');
  }
}
