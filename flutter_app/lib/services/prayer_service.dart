import 'dart:convert';

import 'package:http/http.dart' as http;

const prayerNames = <String, String>{
  'Fajr': 'الفجر',
  'Sunrise': 'الشروق',
  'Dhuhr': 'الظهر',
  'Asr': 'العصر',
  'Maghrib': 'المغرب',
  'Isha': 'العشاء',
};

class NextPrayer {
  const NextPrayer(this.key, this.time, this.minutesLeft);
  final String key;
  final String time;
  final int minutesLeft;
}

int _toMinutes(String hhmm) => int.parse(hhmm.substring(0, 2)) * 60 + int.parse(hhmm.substring(3, 5));

NextPrayer nextPrayer(Map<String, String> times, DateTime now) {
  final current = now.hour * 60 + now.minute;
  for (final key in ['Fajr', 'Dhuhr', 'Asr', 'Maghrib', 'Isha']) {
    final at = _toMinutes(times[key]!);
    if (at > current) return NextPrayer(key, times[key]!, at - current);
  }
  return NextPrayer('Fajr', times['Fajr']!, 24 * 60 - current + _toMinutes(times['Fajr']!));
}

int secondsUntil(NextPrayer next, DateTime now) {
  final target = _toMinutes(next.time) * 60;
  final current = now.hour * 3600 + now.minute * 60 + now.second;
  final diff = target - current;
  return diff > 0 ? diff : diff + 86400;
}

String display12(String hhmm) {
  final hour = int.parse(hhmm.substring(0, 2));
  final minute = hhmm.substring(3, 5);
  final h12 = hour % 12 == 0 ? 12 : hour % 12;
  return '$h12:$minute ${hour < 12 ? 'ص' : 'م'}';
}

const prayerEmoji = <String, String>{
  'Fajr': '🌙',
  'Sunrise': '🌅',
  'Dhuhr': '☀️',
  'Asr': '🌤️',
  'Maghrib': '🌇',
  'Isha': '🌌',
};

Future<dynamic> _getJson(http.Client client, Uri uri) async {
  final response = await client.get(uri);
  if (response.statusCode != 200) throw Exception('HTTP ${response.statusCode}');
  return jsonDecode(utf8.decode(response.bodyBytes));
}

class PrayerService {
  PrayerService({http.Client? client}) : _client = client ?? http.Client();
  final http.Client _client;

  Future<Map<String, String>> timings(String city, String country) async {
    final now = DateTime.now();
    final day = '${now.day.toString().padLeft(2, '0')}-${now.month.toString().padLeft(2, '0')}-${now.year}';
    final uri = Uri.https('api.aladhan.com', '/v1/timingsByCity/$day', {
      'city': city,
      'country': country,
      'method': '5',
    });
    final data = await _getJson(_client, uri);
    final timings = data['data']['timings'] as Map<String, dynamic>;
    return {for (final key in prayerNames.keys) key: (timings[key] as String).substring(0, 5)};
  }
}
