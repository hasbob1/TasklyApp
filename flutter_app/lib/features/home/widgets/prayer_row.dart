import 'package:flutter/material.dart';

import '../../../services/prayer_service.dart';

class PrayerRow extends StatelessWidget {
  const PrayerRow({super.key, required this.prayerKey, required this.time, required this.isNext, required this.passed});
  final String prayerKey;
  final String time;
  final bool isNext;
  final bool passed;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final color = isNext ? scheme.onPrimaryContainer : (passed ? scheme.onSurfaceVariant.withValues(alpha: 0.6) : scheme.onSurface);
    final style = TextStyle(color: color, fontSize: 16, fontWeight: isNext ? FontWeight.bold : FontWeight.w500);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 13),
      decoration: BoxDecoration(color: isNext ? scheme.primaryContainer : null, borderRadius: BorderRadius.circular(16)),
      child: Row(children: [
        Text(prayerEmoji[prayerKey]!, style: const TextStyle(fontSize: 22)),
        const SizedBox(width: 12),
        Expanded(child: Text(prayerNames[prayerKey]!, style: style)),
        Text(display12(time), style: style),
      ]),
    );
  }
}
