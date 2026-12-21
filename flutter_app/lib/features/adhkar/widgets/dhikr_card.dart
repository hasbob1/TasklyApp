import 'package:flutter/material.dart';

import '../../../core/theme.dart';
import '../../../data/adhkar_data.dart';

class DhikrCard extends StatelessWidget {
  const DhikrCard({required this.dhikr, required this.count, required this.onTap});
  final Dhikr dhikr;
  final int count;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final done = count >= dhikr.target;
    return Card(
          shape: kCardShape,
      color: done ? scheme.primaryContainer : null,
      child: InkWell(
        borderRadius: BorderRadius.circular(24),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(18),
          child: Row(children: [
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(dhikr.text,
                    style: TextStyle(fontFamily: 'serif', fontSize: 20, height: 1.8, color: done ? scheme.onPrimaryContainer : scheme.onSurface)),
                const SizedBox(height: 6),
                Text(dhikr.note, style: TextStyle(color: scheme.secondary, fontSize: 12)),
              ]),
            ),
            const SizedBox(width: 14),
            SizedBox(
              width: 72,
              height: 72,
              child: Stack(alignment: Alignment.center, children: [
                SizedBox.expand(
                  child: TweenAnimationBuilder<double>(
                    tween: Tween(end: count / dhikr.target),
                    duration: const Duration(milliseconds: 300),
                    builder: (context, value, _) => CircularProgressIndicator(
                      value: value,
                      strokeWidth: 6,
                      color: done ? scheme.primary : scheme.secondary,
                      backgroundColor: scheme.outlineVariant,
                    ),
                  ),
                ),
                if (done)
                  Icon(Icons.check, color: scheme.primary)
                else
                  Column(mainAxisSize: MainAxisSize.min, children: [
                    Text('$count', style: const TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
                    Text('/${dhikr.target}', style: TextStyle(fontSize: 11, color: scheme.onSurfaceVariant)),
                  ]),
              ]),
            ),
          ]),
        ),
      ),
    );
  }
}
