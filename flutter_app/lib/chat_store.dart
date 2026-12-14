import 'dart:convert';

import 'package:shared_preferences/shared_preferences.dart';

class ChatMessage {
  ChatMessage(this.role, this.text);
  final String role;
  final String text;

  Map<String, dynamic> toJson() => {'role': role, 'text': text};
  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(json['role'] as String, json['text'] as String);
}

String chatTitle(String firstQuestion) {
  final text = firstQuestion.replaceAll(RegExp(r'\s+'), ' ').trim();
  if (text.isEmpty) return 'محادثة جديدة';
  return text.length > 40 ? '${text.substring(0, 40)}…' : text;
}

class Chat {
  Chat({required this.id, this.title = 'محادثة جديدة', DateTime? updatedAt, List<ChatMessage>? items, List<Map<String, dynamic>>? history})
      : updatedAt = updatedAt ?? DateTime.now(),
        items = items ?? [],
        history = history ?? [];

  factory Chat.create() => Chat(id: DateTime.now().microsecondsSinceEpoch);

  final int id;
  String title;
  DateTime updatedAt;
  final List<ChatMessage> items;
  final List<Map<String, dynamic>> history;

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'updatedAt': updatedAt.millisecondsSinceEpoch,
        'items': [for (final m in items) if (m.role != 'step') m.toJson()],
        'history': history,
      };

  factory Chat.fromJson(Map<String, dynamic> json) => Chat(
        id: json['id'] as int,
        title: json['title'] as String,
        updatedAt: DateTime.fromMillisecondsSinceEpoch(json['updatedAt'] as int),
        items: [for (final m in json['items'] as List) ChatMessage.fromJson(Map<String, dynamic>.from(m as Map))],
        history: [for (final h in json['history'] as List) Map<String, dynamic>.from(h as Map)],
      );
}

class ChatStore {
  static const _key = 'chats_v1';

  Future<List<Chat>> load() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString(_key);
    if (raw == null) return [];
    try {
      final chats = [for (final e in jsonDecode(raw) as List) Chat.fromJson(Map<String, dynamic>.from(e as Map))];
      chats.sort((a, b) => b.updatedAt.compareTo(a.updatedAt));
      return chats;
    } catch (_) {
      return [];
    }
  }

  Future<void> save(List<Chat> chats) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_key, jsonEncode([for (final c in chats) c.toJson()]));
  }
}
