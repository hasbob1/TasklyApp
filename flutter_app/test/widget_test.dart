import 'package:flutter_test/flutter_test.dart';
import 'package:noor_flutter/adhkar_data.dart';
import 'package:noor_flutter/chat_store.dart';
import 'package:noor_flutter/scope_guard.dart';
import 'package:noor_flutter/llm.dart';
import 'package:noor_flutter/services.dart';

const _times = {
  'Fajr': '05:00',
  'Sunrise': '06:30',
  'Dhuhr': '12:00',
  'Asr': '15:30',
  'Maghrib': '18:00',
  'Isha': '19:30',
};

void main() {
  test('next prayer is the first upcoming one', () {
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 13, 0));
    expect(next.key, 'Asr');
    expect(next.minutesLeft, 150);
  });

  test('next prayer wraps to tomorrow Fajr after Isha', () {
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 21, 0));
    expect(next.key, 'Fajr');
    expect(next.minutesLeft, 8 * 60);
  });

  test('adhkar ids are unique and targets positive', () {
    final all = adhkar.values.expand((e) => e).toList();
    expect(all.map((d) => d.id).toSet().length, all.length);
    expect(all.every((d) => d.target > 0), isTrue);
  });

  test('gemini tool call keeps its signature part', () {
    final parsed = parseGemini({
      'candidates': [
        {
          'content': {
            'parts': [
              {'functionCall': {'name': 'get_ayah', 'args': {'reference': '2:255'}}, 'thoughtSignature': 'sig'}
            ]
          }
        }
      ]
    });
    final block = (parsed['content'] as List).first as Map<String, dynamic>;
    expect(block['input']['reference'], '2:255');
    expect(block['part']['thoughtSignature'], 'sig');
  });

  test('12 hour display and countdown seconds', () {
    expect(display12('13:00'), '1:00 م');
    expect(display12('00:05'), '12:05 ص');
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 11, 59, 30));
    expect(secondsUntil(next, DateTime(2026, 12, 13, 11, 59, 30)), 30);
  });

  test('scope guard blocks code requests but allows religious questions', () {
    expect(ScopeGuard.isClearlyOffTopic('اكتب لي كود بايثون يطبع الأرقام'), isTrue);
    expect(ScopeGuard.isClearlyOffTopic('write a javascript function'), isTrue);
    expect(ScopeGuard.isClearlyOffTopic('ما معنى التوكل على الله؟'), isFalse);
    expect(ScopeGuard.isClearlyOffTopic('اقرأ لي آية الكرسي'), isFalse);
  });

  test('chat survives a JSON round trip without transient steps', () {
    final chat = Chat(id: 7, title: chatTitle('سؤال'), history: [
      {'role': 'user', 'content': 'سؤال'},
    ]);
    chat.items
      ..add(ChatMessage('user', 'سؤال'))
      ..add(ChatMessage('step', 'x'))
      ..add(ChatMessage('assistant', 'جواب'));
    final restored = Chat.fromJson(chat.toJson());
    expect(restored.id, 7);
    expect(restored.items.map((m) => m.role).toList(), ['user', 'assistant']);
    expect(restored.history.first['content'], 'سؤال');
    expect(chatTitle('كلمة ' * 30).endsWith('…'), isTrue);
  });
}
