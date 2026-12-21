import 'dart:async';

import 'package:flutter/material.dart';

import '../../core/theme.dart';
import '../../data/adhkar_data.dart';
import '../../services/prayer_service.dart';
import '../../state/app_state.dart';
import 'widgets/hero_card.dart';
import 'widgets/prayer_row.dart';

class HomePage extends StatefulWidget {
  const HomePage({super.key, required this.state});
  final AppState state;

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  final _service = PrayerService();
  Map<String, String>? _times;
  String? _error;
  var _loading = true;
  var _loadedFor = '';
  var _now = DateTime.now();
  Timer? _ticker;

  @override
  void initState() {
    super.initState();
    widget.state.addListener(_onStateChanged);
    _ticker = Timer.periodic(const Duration(seconds: 1), (_) => setState(() => _now = DateTime.now()));
    _load();
  }

  @override
  void dispose() {
    _ticker?.cancel();
    widget.state.removeListener(_onStateChanged);
    super.dispose();
  }

  void _onStateChanged() {
    if (_loadedFor != '${widget.state.city}|${widget.state.country}') _load();
  }

  Future<void> _load() async {
    _loadedFor = '${widget.state.city}|${widget.state.country}';
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final times = await _service.timings(widget.state.city, widget.state.country);
      if (!mounted) return;
      setState(() {
        _times = times;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = 'تعذر تحميل المواقيت. تأكد من الإنترنت ثم أعد المحاولة.';
        _loading = false;
      });
    }
  }

  AdhkarSummary _summary() {
    final category = _now.hour < 12 ? 'morning' : (_now.hour < 21 ? 'evening' : 'sleep');
    final items = adhkar[category]!;
    final done = items.where((d) => (widget.state.counts[d.id] ?? 0) >= d.target).length;
    return AdhkarSummary(category, done, items.length);
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final times = _times;
    final next = times == null ? null : nextPrayer(times, _now);
    final summary = _summary();
    return ListView(padding: const EdgeInsets.fromLTRB(20, 12, 20, 24), children: [
      Row(children: [
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('السلام عليكم',
                style: Theme.of(context).textTheme.headlineMedium?.copyWith(color: scheme.primary, fontWeight: FontWeight.bold)),
            Text('${widget.state.city} • ${widget.state.country}', style: TextStyle(color: scheme.onSurfaceVariant)),
          ]),
        ),
        IconButton(onPressed: _load, icon: const Icon(Icons.refresh)),
      ]),
      const SizedBox(height: 16),
      if (_loading && times == null) const Padding(padding: EdgeInsets.all(60), child: Center(child: CircularProgressIndicator())),
      if (_error != null)
        Card(
          shape: kCardShape,
          color: scheme.errorContainer,
          child: Padding(
            padding: const EdgeInsets.all(20),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(_error!, style: TextStyle(color: scheme.onErrorContainer)),
              const SizedBox(height: 12),
              FilledButton(onPressed: _load, child: const Text('إعادة المحاولة')),
            ]),
          ),
        ),
      if (times != null && next != null) ...[
        HeroCard(next: next, seconds: secondsUntil(next, _now)),
        const SizedBox(height: 16),
        Card(
          shape: kCardShape,
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Column(children: [
              for (final key in prayerNames.keys)
                PrayerRow(prayerKey: key, time: times[key]!, isNext: key == next.key, passed: _isPassed(times[key]!)),
            ]),
          ),
        ),
        const SizedBox(height: 16),
        Card(
          shape: kCardShape,
          color: scheme.secondaryContainer,
          child: InkWell(
            borderRadius: BorderRadius.circular(24),
            onTap: () => widget.state.goTo(1),
            child: Padding(
              padding: const EdgeInsets.all(20),
              child: Row(children: [
                Expanded(
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    Text(categoryTitles[summary.category]!,
                        style: Theme.of(context).textTheme.titleLarge?.copyWith(color: scheme.onSecondaryContainer)),
                    const SizedBox(height: 6),
                    Text('أنجزت ${summary.done} من ${summary.total}', style: TextStyle(color: scheme.onSecondaryContainer)),
                    const SizedBox(height: 8),
                    LinearProgressIndicator(value: summary.done / summary.total, borderRadius: BorderRadius.circular(8)),
                  ]),
                ),
                Icon(Icons.chevron_left, color: scheme.onSecondaryContainer),
              ]),
            ),
          ),
        ),
      ],
    ]);
  }

  bool _isPassed(String hhmm) => int.parse(hhmm.substring(0, 2)) * 60 + int.parse(hhmm.substring(3, 5)) < _now.hour * 60 + _now.minute;
}

class AdhkarSummary {
  const AdhkarSummary(this.category, this.done, this.total);
  final String category;
  final int done;
  final int total;
}
