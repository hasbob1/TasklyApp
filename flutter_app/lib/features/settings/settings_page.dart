import 'package:flutter/material.dart';

import '../../core/theme.dart';
import '../../state/app_state.dart';
import '../auth/auth_service.dart';

class SettingsPage extends StatefulWidget {
  const SettingsPage({super.key, required this.state, required this.auth, required this.user, required this.onLogin});
  final AppState state;
  final AuthGateway auth;
  final AppUser? user;
  final VoidCallback onLogin;

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  late final _city = TextEditingController(text: widget.state.city);
  late final _country = TextEditingController(text: widget.state.country);

  Future<void> _saveAll() => widget.state.saveSettings(city: _city.text.trim(), country: _country.text.trim());

  Widget _section(BuildContext context, String title, List<Widget> children) => Card(
        shape: kCardShape,
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(title, style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 12),
            for (final c in children) Padding(padding: const EdgeInsets.only(bottom: 12), child: c),
          ]),
        ),
      );

  Widget _account(BuildContext context) {
    final user = widget.user;
    final scheme = Theme.of(context).colorScheme;
    if (user == null) {
      return _section(context, 'الحساب', [
        Text('أنت تستخدم التطبيق كضيف، وتقدمك محفوظ على هذا الجهاز فقط.', style: TextStyle(color: scheme.onSurfaceVariant)),
        FilledButton.icon(onPressed: widget.onLogin, icon: const Icon(Icons.login), label: const Text('تسجيل الدخول بحساب Google')),
      ]);
    }
    final name = (user.name?.isNotEmpty ?? false) ? user.name! : (user.email ?? 'مستخدم');
    final photo = user.photoUrl;
    return _section(context, 'الحساب', [
      Row(children: [
        CircleAvatar(
          radius: 28,
          backgroundImage: photo == null ? null : NetworkImage(photo),
          child: photo == null ? Text(name.characters.first.toUpperCase()) : null,
        ),
        const SizedBox(width: 14),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(name, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
            if (user.email != null) Text(user.email!, style: TextStyle(color: scheme.onSurfaceVariant)),
          ]),
        ),
      ]),
      OutlinedButton.icon(onPressed: widget.auth.signOut, icon: const Icon(Icons.logout), label: const Text('تسجيل الخروج')),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return ListView(padding: const EdgeInsets.fromLTRB(20, 12, 20, 24), children: [
      Text('الإعدادات', style: Theme.of(context).textTheme.headlineMedium?.copyWith(color: scheme.primary, fontWeight: FontWeight.bold)),
      const SizedBox(height: 16),
      _account(context),
      const SizedBox(height: 16),
      _section(context, 'الموقع', [
        TextField(controller: _city, decoration: noorInputDecoration(labelText: 'المدينة (بالإنجليزية)')),
        TextField(controller: _country, decoration: noorInputDecoration(labelText: 'الدولة (بالإنجليزية)')),
        OutlinedButton(onPressed: _saveAll, child: const Text('حفظ الموقع')),
      ]),
    ]);
  }
}
