import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../core/theme.dart';
import '../../data/adhkar_data.dart';
import '../../state/app_state.dart';
import 'widgets/dhikr_card.dart';

class AdhkarPage extends StatefulWidget {
  const AdhkarPage({super.key, required this.state});
  final AppState state;

  @override
  State<AdhkarPage> createState() => _AdhkarPageState();
}

class _AdhkarPageState extends State<AdhkarPage> {
  var _category = 'morning';

  @override
  Widget build(BuildContext context) {
    final state = widget.state;
    final scheme = Theme.of(context).colorScheme;
    final items = adhkar[_category]!;
    final done = items.where((d) => (state.counts[d.id] ?? 0) >= d.target).length;
    return ListView(padding: const EdgeInsets.fromLTRB(20, 12, 20, 24), children: [
      Text('الأذكار', style: Theme.of(context).textTheme.headlineMedium?.copyWith(color: scheme.primary, fontWeight: FontWeight.bold)),
      Text('اضغط على الذكر لتسجيل كل مرة', style: TextStyle(color: scheme.onSurfaceVariant)),
      const SizedBox(height: 12),
      Wrap(spacing: 8, children: [
        for (final e in categoryTitles.entries)
          ChoiceChip(
            label: Text(e.value.replaceFirst('أذكار ', '')),
            selected: _category == e.key,
            onSelected: (_) => setState(() => _category = e.key),
          ),
      ]),
      const SizedBox(height: 12),
      Row(children: [
        Expanded(child: Text('أنجزت $done من ${items.length}', style: Theme.of(context).textTheme.titleMedium)),
        IconButton(onPressed: () => state.resetCategory(_category), icon: const Icon(Icons.refresh)),
      ]),
      LinearProgressIndicator(value: done / items.length, borderRadius: BorderRadius.circular(8)),
      const SizedBox(height: 14),
      if (done == items.length)
        Padding(
          padding: const EdgeInsets.only(bottom: 14),
          child: Card(
          shape: kCardShape,
            color: scheme.primaryContainer,
            child: Padding(
              padding: const EdgeInsets.all(18),
              child: Text('ما شاء الله، أتممت ${categoryTitles[_category]} 🤲',
                  style: TextStyle(color: scheme.onPrimaryContainer, fontWeight: FontWeight.w600)),
            ),
          ),
        ),
      for (final dhikr in items)
        Padding(
          padding: const EdgeInsets.only(bottom: 14),
          child: DhikrCard(
            dhikr: dhikr,
            count: state.counts[dhikr.id] ?? 0,
            onTap: () {
              state.increment(dhikr, 1);
              HapticFeedback.selectionClick();
            },
          ),
        ),
    ]);
  }
}
