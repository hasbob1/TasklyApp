import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'adhkar_data.dart';
import 'agent.dart';
import 'chat_store.dart';
import 'llm.dart';
import 'scope_guard.dart';
import 'services.dart';
import 'state.dart';

const _green = Color(0xFF0F5C47);
const _heroColors = [Color(0xFF0B4A39), Color(0xFF1C8466)];

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final state = AppState();
  await state.load();
  runApp(NoorApp(state: state));
}

const _cardShape = RoundedRectangleBorder(borderRadius: BorderRadius.all(Radius.circular(24)));

InputDecoration _dec({String? labelText, String? hintText, String? helperText, Widget? suffixIcon, double radius = 16}) =>
    InputDecoration(
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(radius)),
      labelText: labelText,
      hintText: hintText,
      helperText: helperText,
      suffixIcon: suffixIcon,
    );

ThemeData _theme(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final scheme = ColorScheme.fromSeed(
    seedColor: _green,
    brightness: brightness,
    secondary: dark ? const Color(0xFFE6C27A) : const Color(0xFF8A6100),
  ).copyWith(surfaceContainerLow: dark ? const Color(0xFF16201B) : Colors.white);
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: dark ? const Color(0xFF0E1512) : const Color(0xFFF6F4EE),
  );
}

class NoorApp extends StatelessWidget {
  const NoorApp({super.key, required this.state});
  final AppState state;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'نور',
      debugShowCheckedModeBanner: false,
      theme: _theme(Brightness.light),
      darkTheme: _theme(Brightness.dark),
      builder: (context, child) => Directionality(textDirection: TextDirection.rtl, child: child!),
      home: NoorShell(state: state),
    );
  }
}

class NoorShell extends StatelessWidget {
  const NoorShell({super.key, required this.state});
  final AppState state;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: state,
      builder: (context, _) => Scaffold(
        body: SafeArea(
          child: IndexedStack(index: state.tab, children: [
            HomePage(state: state),
            AdhkarPage(state: state),
            AssistantPage(state: state),
            SettingsPage(state: state),
          ]),
        ),
        bottomNavigationBar: NavigationBar(
          selectedIndex: state.tab,
          onDestinationSelected: state.goTo,
          destinations: const [
            NavigationDestination(icon: Icon(Icons.access_time), label: 'الصلاة'),
            NavigationDestination(icon: Icon(Icons.menu_book), label: 'الأذكار'),
            NavigationDestination(icon: Icon(Icons.auto_awesome), label: 'المساعد'),
            NavigationDestination(icon: Icon(Icons.settings), label: 'الإعدادات'),
          ],
        ),
      ),
    );
  }
}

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
        Card(shape: _cardShape, 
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
        _HeroCard(next: next, seconds: secondsUntil(next, _now)),
        const SizedBox(height: 16),
        Card(shape: _cardShape, 
          child: Padding(
            padding: const EdgeInsets.all(10),
            child: Column(children: [
              for (final key in prayerNames.keys)
                _PrayerRow(prayerKey: key, time: times[key]!, isNext: key == next.key, passed: _isPassed(times[key]!)),
            ]),
          ),
        ),
        const SizedBox(height: 16),
        Card(shape: _cardShape, 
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

class _HeroCard extends StatelessWidget {
  const _HeroCard({required this.next, required this.seconds});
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
        gradient: const LinearGradient(colors: _heroColors, begin: Alignment.topRight, end: Alignment.bottomLeft),
      ),
      child: Stack(children: [
        Positioned(
          bottom: -50,
          right: -10,
          child: Text('☪', style: TextStyle(fontSize: 170, color: Colors.white.withOpacity(0.10))),
        ),
        Padding(
          padding: const EdgeInsets.all(24),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('الصلاة القادمة', style: TextStyle(color: Colors.white.withOpacity(0.8))),
            Text('${prayerEmoji[next.key]} ${prayerNames[next.key]}',
                style: const TextStyle(color: Colors.white, fontSize: 32, fontWeight: FontWeight.bold)),
            Text('عند ${display12(next.time)}', style: TextStyle(color: Colors.white.withOpacity(0.85), fontSize: 16)),
            const SizedBox(height: 20),
            Text('المتبقي', style: TextStyle(color: Colors.white.withOpacity(0.7), fontSize: 12)),
            Text(countdown,
                textDirection: TextDirection.ltr,
                style: const TextStyle(color: Colors.white, fontSize: 44, fontWeight: FontWeight.w300, fontFamily: 'monospace')),
          ]),
        ),
      ]),
    );
  }
}

class _PrayerRow extends StatelessWidget {
  const _PrayerRow({required this.prayerKey, required this.time, required this.isNext, required this.passed});
  final String prayerKey;
  final String time;
  final bool isNext;
  final bool passed;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final color = isNext ? scheme.onPrimaryContainer : (passed ? scheme.onSurfaceVariant.withOpacity(0.6) : scheme.onSurface);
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
          child: Card(shape: _cardShape, 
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
          child: _DhikrCard(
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

class _DhikrCard extends StatelessWidget {
  const _DhikrCard({required this.dhikr, required this.count, required this.onTap});
  final Dhikr dhikr;
  final int count;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final done = count >= dhikr.target;
    return Card(shape: _cardShape, 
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

const _suggestions = [
  'ما معنى التوكل على الله وكيف أطبقه؟',
  'اقرأ لي آية الكرسي مع تفسيرها',
  'ما الصلاة القادمة وكم باقي عليها؟',
  'سجّل لي الذكر الأول من أذكار الصباح',
];

class AssistantPage extends StatefulWidget {
  const AssistantPage({super.key, required this.state});
  final AppState state;

  @override
  State<AssistantPage> createState() => _AssistantPageState();
}

class _AssistantPageState extends State<AssistantPage> {
  final _controller = TextEditingController();
  final _scroll = ScrollController();
  final _store = ChatStore();
  final _chats = <Chat>[];
  Chat _chat = Chat.create();
  var _busy = false;

  @override
  void initState() {
    super.initState();
    _restore();
  }

  @override
  void dispose() {
    _controller.dispose();
    _scroll.dispose();
    super.dispose();
  }

  Future<void> _restore() async {
    final saved = await _store.load();
    if (!mounted || saved.isEmpty) return;
    setState(() {
      _chats
        ..clear()
        ..addAll(saved);
      if (_chat.items.isEmpty && !_busy) _chat = saved.first;
    });
    _scrollDown();
  }

  Future<void> _persist(Chat chat) async {
    chat.updatedAt = DateTime.now();
    if (!_chats.any((c) => c.id == chat.id)) _chats.insert(0, chat);
    _chats.sort((a, b) => b.updatedAt.compareTo(a.updatedAt));
    await _store.save(_chats);
  }

  String _stepLabel(String tool) => switch (tool) {
        'search_quran' || 'get_ayah' => '🔎 أبحث في القرآن الكريم…',
        'get_hadith' => '📖 أراجع نص الحديث…',
        'get_prayer_times' || 'get_next_prayer' => '🕌 أراجع مواقيت الصلاة…',
        'get_adhkar_progress' || 'increment_dhikr' => '📿 أحدّث الأذكار…',
        _ => '⚙️ أنفّذ: $tool',
      };

  void _scrollDown() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_scroll.hasClients) _scroll.animateTo(_scroll.position.maxScrollExtent, duration: const Duration(milliseconds: 250), curve: Curves.easeOut);
    });
  }

  void _newChat() {
    if (_busy) return;
    setState(() => _chat = Chat.create());
  }

  Future<void> _deleteChat(Chat chat) async {
    if (_busy && chat.id == _chat.id) return;
    setState(() {
      _chats.removeWhere((c) => c.id == chat.id);
      if (_chat.id == chat.id) _chat = Chat.create();
    });
    await _store.save(_chats);
  }

  String _formatChatTime(DateTime d) {
    String two(int v) => v.toString().padLeft(2, '0');
    return '${d.day}/${d.month} • ${display12('${two(d.hour)}:${two(d.minute)}')}';
  }

  Future<void> _openChats() async {
    await showModalBottomSheet<void>(
      context: context,
      showDragHandle: true,
      isScrollControlled: true,
      builder: (sheetContext) => StatefulBuilder(
        builder: (sheetContext, setSheet) {
          final scheme = Theme.of(sheetContext).colorScheme;
          return SafeArea(
            child: ConstrainedBox(
              constraints: BoxConstraints(maxHeight: MediaQuery.of(sheetContext).size.height * 0.7),
              child: Padding(
                padding: const EdgeInsets.fromLTRB(20, 0, 20, 16),
                child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Row(children: [
                    Expanded(child: Text('المحادثات', style: Theme.of(sheetContext).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold))),
                    FilledButton.icon(
                      onPressed: () {
                        Navigator.pop(sheetContext);
                        _newChat();
                      },
                      icon: const Icon(Icons.add),
                      label: const Text('محادثة جديدة'),
                    ),
                  ]),
                  const SizedBox(height: 12),
                  if (_chats.isEmpty)
                    Padding(padding: const EdgeInsets.symmetric(vertical: 16), child: Text('لا توجد محادثات محفوظة بعد', style: TextStyle(color: scheme.onSurfaceVariant)))
                  else
                    Flexible(
                      child: ListView.builder(
                        shrinkWrap: true,
                        itemCount: _chats.length,
                        itemBuilder: (context, index) {
                          final chat = _chats[index];
                          return ListTile(
                            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
                            selected: chat.id == _chat.id,
                            selectedTileColor: scheme.primaryContainer,
                            title: Text(chat.title, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontWeight: FontWeight.w600)),
                            subtitle: Text(_formatChatTime(chat.updatedAt)),
                            onTap: () {
                              Navigator.pop(sheetContext);
                              if (_busy) return;
                              setState(() => _chat = chat);
                              _scrollDown();
                            },
                            trailing: IconButton(
                              icon: const Icon(Icons.delete_outline),
                              onPressed: () async {
                                final confirmed = await showDialog<bool>(
                                  context: sheetContext,
                                  builder: (dialogContext) => AlertDialog(
                                    title: const Text('حذف المحادثة؟'),
                                    content: Text('سيتم حذف «${chat.title}» نهائياً.'),
                                    actions: [
                                      TextButton(onPressed: () => Navigator.pop(dialogContext, false), child: const Text('إلغاء')),
                                      TextButton(onPressed: () => Navigator.pop(dialogContext, true), child: const Text('حذف')),
                                    ],
                                  ),
                                );
                                if (confirmed == true) {
                                  await _deleteChat(chat);
                                  setSheet(() {});
                                }
                              },
                            ),
                          );
                        },
                      ),
                    ),
                ]),
              ),
            ),
          );
        },
      ),
    );
  }

  Future<void> _send([String? preset]) async {
    final text = (preset ?? _controller.text).trim();
    if (text.isEmpty || _busy) return;
    _controller.clear();
    final chat = _chat;
    if (chat.items.isEmpty) chat.title = chatTitle(text);
    setState(() => chat.items.add(ChatMessage('user', text)));
    _scrollDown();

    if (ScopeGuard.isClearlyOffTopic(text)) {
      setState(() => chat.items.add(ChatMessage('assistant', ScopeGuard.refusal)));
      await _persist(chat);
      _scrollDown();
      return;
    }

    setState(() => _busy = true);
    final turnStart = chat.history.length;
    chat.history.add({'role': 'user', 'content': text});
    final state = widget.state;
    final agent = NoorAgent(
      llm: LlmRouter(),
      tools: NoorTools(
        city: state.city,
        country: state.country,
        counts: () => state.counts,
        increment: state.increment,
        openTab: state.goTo,
      ),
    );
    try {
      final answer = await agent.run(chat.history, (tool) {
        if (mounted) setState(() => chat.items.add(ChatMessage('step', _stepLabel(tool))));
      });
      final reply = answer.trim().isEmpty ? 'لم أتمكن من إنتاج إجابة، حاول إعادة صياغة السؤال.' : answer;
      if (mounted) setState(() => chat.items.add(ChatMessage('assistant', reply)));
    } catch (e) {
      chat.history.removeRange(turnStart, chat.history.length);
      if (mounted) setState(() => chat.items.add(ChatMessage('error', '$e')));
    }
    await _persist(chat);
    if (mounted) setState(() => _busy = false);
    _scrollDown();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final items = _chat.items;
    return Column(children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(20, 12, 8, 8),
        child: Row(children: [
          Container(
            width: 44,
            height: 44,
            alignment: Alignment.center,
            decoration: const BoxDecoration(shape: BoxShape.circle, gradient: LinearGradient(colors: _heroColors)),
            child: const Text('☪', style: TextStyle(color: Colors.white, fontSize: 22)),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('مساعد نور', style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold)),
              Text('متخصص في الدين الإسلامي فقط', style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant)),
            ]),
          ),
          IconButton(onPressed: _openChats, tooltip: 'المحادثات', icon: const Icon(Icons.history)),
          IconButton(onPressed: _busy ? null : _newChat, tooltip: 'محادثة جديدة', icon: const Icon(Icons.add)),
        ]),
      ),
      Expanded(
        child: items.isEmpty
            ? Center(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
                  child: Column(mainAxisSize: MainAxisSize.min, children: [
                    Text('☪', style: TextStyle(fontSize: 56, color: scheme.primary)),
                    const SizedBox(height: 8),
                    Text('كيف أساعدك اليوم؟', style: Theme.of(context).textTheme.titleLarge),
                    const SizedBox(height: 20),
                    for (final s in _suggestions)
                      Padding(
                        padding: const EdgeInsets.symmetric(vertical: 3),
                        child: SizedBox(width: double.infinity, child: ActionChip(label: Text(s), onPressed: () => _send(s))),
                      ),
                  ]),
                ),
              )
            : ListView.builder(
                controller: _scroll,
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
                itemCount: items.length,
                itemBuilder: (context, index) => _BubbleView(items[index]),
              ),
      ),
      if (_busy)
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 6),
          child: Row(children: [
            const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2)),
            const SizedBox(width: 8),
            Text('نور يفكّر…', style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant)),
          ]),
        ),
      Padding(
        padding: const EdgeInsets.fromLTRB(16, 6, 16, 12),
        child: Row(children: [
          Expanded(
            child: TextField(
              controller: _controller,
              minLines: 1,
              maxLines: 4,
              textInputAction: TextInputAction.send,
              onSubmitted: (_) => _send(),
              decoration: _dec(hintText: 'اسأل عن آية أو حديث أو موقف…', radius: 28),
            ),
          ),
          const SizedBox(width: 8),
          IconButton.filled(onPressed: _busy ? null : _send, icon: const Icon(Icons.send), iconSize: 24),
        ]),
      ),
    ]);
  }
}

class _BubbleView extends StatelessWidget {
  const _BubbleView(this.item);
  final ChatMessage item;

  List<TextSpan> _spans(String text, Color color) {
    final spans = <TextSpan>[];
    final lines = text.split('\n');
    for (var i = 0; i < lines.length; i++) {
      var line = lines[i];
      final heading = line.trimLeft().startsWith('#');
      if (heading) {
        line = line.trimLeft().replaceFirst(RegExp(r'^#+'), '').trim();
      } else if (line.trimLeft().startsWith('- ') || line.trimLeft().startsWith('* ')) {
        line = '• ${line.trimLeft().substring(2)}';
      }
      final parts = line.split('**');
      for (var p = 0; p < parts.length; p++) {
        spans.add(TextSpan(text: parts[p], style: (heading || p.isOdd) ? const TextStyle(fontWeight: FontWeight.bold) : null));
      }
      if (i < lines.length - 1) spans.add(const TextSpan(text: '\n'));
    }
    return spans;
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    if (item.role == 'step') {
      return Padding(
        padding: const EdgeInsets.symmetric(vertical: 4),
        child: Center(child: Text(item.text, style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant))),
      );
    }
    final isUser = item.role == 'user';
    final background = isUser ? scheme.primary : (item.role == 'error' ? scheme.errorContainer : scheme.surfaceContainerLow);
    final foreground = isUser ? scheme.onPrimary : (item.role == 'error' ? scheme.onErrorContainer : scheme.onSurface);
    return Align(
      alignment: isUser ? AlignmentDirectional.centerStart : AlignmentDirectional.centerEnd,
      child: Container(
        constraints: const BoxConstraints(maxWidth: 340),
        margin: const EdgeInsets.symmetric(vertical: 5),
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
        decoration: BoxDecoration(color: background, borderRadius: BorderRadius.circular(20)),
        child: SelectableText.rich(
          TextSpan(style: TextStyle(color: foreground, fontSize: 16, height: 1.6), children: _spans(item.text, foreground)),
        ),
      ),
    );
  }
}

class SettingsPage extends StatefulWidget {
  const SettingsPage({super.key, required this.state});
  final AppState state;

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  late final _city = TextEditingController(text: widget.state.city);
  late final _country = TextEditingController(text: widget.state.country);
  var _testing = false;
  String? _result;
  var _ok = false;

  Future<void> _saveAll() => widget.state.saveSettings(city: _city.text.trim(), country: _country.text.trim());

  Future<void> _test() async {
    setState(() {
      _testing = true;
      _result = null;
    });
    try {
      await LlmRouter().complete('', [
        {'role': 'user', 'content': 'قل: تم'}
      ], []);
      _ok = true;
      _result = 'المساعد يعمل (${LlmRouter.lastModel})';
    } catch (e) {
      _ok = false;
      _result = '$e';
    }
    if (mounted) setState(() => _testing = false);
  }

  Widget _section(BuildContext context, String title, List<Widget> children) => Card(shape: _cardShape, 
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(title, style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 12),
            for (final c in children) Padding(padding: const EdgeInsets.only(bottom: 12), child: c),
          ]),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return ListView(padding: const EdgeInsets.fromLTRB(20, 12, 20, 24), children: [
      Text('الإعدادات', style: Theme.of(context).textTheme.headlineMedium?.copyWith(color: scheme.primary, fontWeight: FontWeight.bold)),
      const SizedBox(height: 16),
      _section(context, 'المساعد الذكي', [
        FilledButton(
          onPressed: _testing ? null : _test,
          child: _testing
              ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
              : const Text('اختبار المساعد'),
        ),
        if (_result != null) Text(_result!, style: TextStyle(color: _ok ? scheme.primary : scheme.error)),
      ]),
      const SizedBox(height: 16),
      _section(context, 'الموقع', [
        TextField(controller: _city, decoration: _dec(labelText: 'المدينة (بالإنجليزية)')),
        TextField(controller: _country, decoration: _dec(labelText: 'الدولة (بالإنجليزية)')),
        OutlinedButton(onPressed: _saveAll, child: const Text('حفظ الموقع')),
      ]),
    ]);
  }
}
