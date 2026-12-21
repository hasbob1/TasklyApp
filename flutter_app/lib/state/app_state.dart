import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../data/adhkar_data.dart';

class AppState extends ChangeNotifier {
  late SharedPreferences _prefs;
  String city = 'Cairo';
  String country = 'Egypt';
  Map<String, int> counts = {};
  int tab = 0;
  String _uid = 'guest';

  String get _dayKey {
    final now = DateTime.now();
    return 'adhkar_${_uid}_${now.year}-${now.month}-${now.day}';
  }

  Future<void> load() async {
    _prefs = await SharedPreferences.getInstance();
    city = _prefs.getString('city') ?? city;
    country = _prefs.getString('country') ?? country;
    counts = Map<String, int>.from(jsonDecode(_prefs.getString(_dayKey) ?? '{}') as Map);
    notifyListeners();
  }

  void useAccount(String? uid) {
    _uid = uid ?? 'guest';
    counts = Map<String, int>.from(jsonDecode(_prefs.getString(_dayKey) ?? '{}') as Map);
    notifyListeners();
  }

  Future<void> saveSettings({
    required String city,
    required String country,
  }) async {
    this.city = city;
    this.country = country;
    await _prefs.setString('city', city);
    await _prefs.setString('country', country);
    notifyListeners();
  }

  int increment(Dhikr dhikr, int times) {
    final next = ((counts[dhikr.id] ?? 0) + times).clamp(0, dhikr.target).toInt();
    counts[dhikr.id] = next;
    _persistCounts();
    return next;
  }

  void resetCategory(String category) {
    counts.removeWhere((key, _) => key.startsWith('${category}_'));
    _persistCounts();
  }

  void goTo(int index) {
    tab = index;
    notifyListeners();
  }

  void _persistCounts() {
    _prefs.setString(_dayKey, jsonEncode(counts));
    notifyListeners();
  }
}
