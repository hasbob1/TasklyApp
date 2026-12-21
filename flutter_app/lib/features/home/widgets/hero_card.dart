import 'package:flutter/material.dart';

import '../../../core/theme.dart';
import '../../../services/prayer_service.dart';

class HeroCard extends StatelessWidget {
  const HeroCard({required this.next, required this.seconds});
  final NextPrayer next;
  final int seconds;

  @override
  Widget build(BuildContext context) {
    String two(int v) => v.toString().padLeft(2, '0');
    final countdown = '${two(seconds ~/ 3600)}:${two((seconds % 3600) ~/ 60)}:${two(seconds % 60)}';
    return Container(
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(28),
        gradient: const LinearGradient(colors: kHeroColors, begin: Alignment.topRight, end: Alignment.bottomLeft),
      ),
      child: Stack(children: [
        Positioned(
          bottom: -50,
          right: -10,
          child: Text('☪', style: TextStyle(fontSize: 170, color: Colors.white.withValues(alpha: 0.10))),
        ),
        Padding(
          padding: const EdgeInsets.all(24),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('الصلاة القادمة', style: TextStyle(color: Colors.white.withValues(alpha: 0.8))),
            Text('${prayerEmoji[next.key]} ${prayerNames[next.key]}',
                style: const TextStyle(color: Colors.white, fontSize: 32, fontWeight: FontWeight.bold)),
            Text('عند ${display12(next.time)}', style: TextStyle(color: Colors.white.withValues(alpha: 0.85), fontSize: 16)),
            const SizedBox(height: 20),
            Text('المتبقي', style: TextStyle(color: Colors.white.withValues(alpha: 0.7), fontSize: 12)),
            Text(countdown,
                textDirection: TextDirection.ltr,
                style: const TextStyle(color: Colors.white, fontSize: 44, fontWeight: FontWeight.w300, fontFamily: 'monospace')),
          ]),
        ),
      ]),
    );
  }
}
