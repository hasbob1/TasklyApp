import 'package:flutter/material.dart';

const kGreen = Color(0xFF0F5C47);
const kGold = Color(0xFFE6C27A);
const kHeroColors = [Color(0xFF0B4A39), Color(0xFF1C8466)];

const kCardShape = RoundedRectangleBorder(borderRadius: BorderRadius.all(Radius.circular(24)));

InputDecoration noorInputDecoration({
  String? labelText,
  String? hintText,
  String? helperText,
  Widget? suffixIcon,
  double radius = 16,
}) =>
    InputDecoration(
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(radius)),
      labelText: labelText,
      hintText: hintText,
      helperText: helperText,
      suffixIcon: suffixIcon,
    );

ThemeData buildNoorTheme(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final scheme = ColorScheme.fromSeed(
    seedColor: kGreen,
    brightness: brightness,
    secondary: dark ? kGold : const Color(0xFF8A6100),
  ).copyWith(surfaceContainerLow: dark ? const Color(0xFF16201B) : Colors.white);
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: dark ? const Color(0xFF0E1512) : const Color(0xFFF6F4EE),
  );
}
