import 'package:flutter/material.dart';

import '../../core/theme.dart';
import 'auth_service.dart';
import 'widgets/fade_slide.dart';
import 'widgets/login_art.dart';

class LoginPage extends StatefulWidget {
  const LoginPage({super.key, required this.auth, required this.onGuest});
  final AuthGateway auth;
  final VoidCallback onGuest;

  @override
  State<LoginPage> createState() => _LoginPageState();
}

class _LoginPageState extends State<LoginPage> {
  var _busy = false;
  String? _error;

  Future<void> _signIn() async {
    setState(() {
      _busy = true;
      _error = null;
    });
    final error = await widget.auth.signInWithGoogle();
    if (!mounted) return;
    setState(() {
      _busy = false;
      _error = error;
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: DecoratedBox(
        decoration: const BoxDecoration(
          gradient: LinearGradient(colors: kHeroColors, begin: Alignment.topRight, end: Alignment.bottomLeft),
        ),
        child: Stack(children: [
          const Positioned.fill(child: IslamicPattern()),
          SafeArea(
            bottom: false,
            child: LayoutBuilder(
              builder: (context, constraints) => SingleChildScrollView(
                child: ConstrainedBox(
                  constraints: BoxConstraints(minHeight: constraints.maxHeight),
                  child: Column(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
                    Padding(
                      padding: EdgeInsets.only(top: constraints.maxHeight * 0.05, bottom: 28),
                      child: const FadeSlide(child: _Header()),
                    ),
                    FadeSlide(
                      delay: const Duration(milliseconds: 200),
                      offset: 40,
                      child: _LoginPanel(
                        available: widget.auth.available,
                        busy: _busy,
                        error: _error,
                        onSignIn: _signIn,
                        onGuest: widget.onGuest,
                      ),
                    ),
                  ]),
                ),
              ),
            ),
          ),
        ]),
      ),
    );
  }
}

class _Header extends StatelessWidget {
  const _Header();

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 24),
      child: Column(mainAxisSize: MainAxisSize.min, children: [
        const NoorLogo(),
        const SizedBox(height: 20),
        const Text('نور', style: TextStyle(fontSize: 44, height: 1.1, fontWeight: FontWeight.bold, color: Colors.white)),
        const SizedBox(height: 6),
        Text('رفيقك الإسلامي اليومي', style: TextStyle(fontSize: 16, color: Colors.white.withValues(alpha: 0.8))),
        const SizedBox(height: 20),
        const Wrap(alignment: WrapAlignment.center, spacing: 8, runSpacing: 8, children: [
          _FeatureChip(Icons.access_time_rounded, 'مواقيت الصلاة'),
          _FeatureChip(Icons.menu_book_rounded, 'الأذكار اليومية'),
          _FeatureChip(Icons.cloud_done_rounded, 'حفظ تقدمك'),
        ]),
      ]),
    );
  }
}

class _FeatureChip extends StatelessWidget {
  const _FeatureChip(this.icon, this.label);
  final IconData icon;
  final String label;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
      decoration: BoxDecoration(
        color: Colors.white.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: Colors.white.withValues(alpha: 0.18)),
      ),
      child: Row(mainAxisSize: MainAxisSize.min, children: [
        Icon(icon, size: 16, color: kGold),
        const SizedBox(width: 6),
        Text(label, style: TextStyle(fontSize: 13, color: Colors.white.withValues(alpha: 0.92))),
      ]),
    );
  }
}

class _LoginPanel extends StatelessWidget {
  const _LoginPanel({
    required this.available,
    required this.busy,
    required this.error,
    required this.onSignIn,
    required this.onGuest,
  });
  final bool available;
  final bool busy;
  final String? error;
  final VoidCallback onSignIn;
  final VoidCallback onGuest;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final bottomInset = MediaQuery.of(context).padding.bottom;
    return Container(
      width: double.infinity,
      padding: EdgeInsets.fromLTRB(24, 28, 24, 20 + bottomInset),
      decoration: BoxDecoration(
        color: scheme.surface,
        borderRadius: const BorderRadius.vertical(top: Radius.circular(36)),
        boxShadow: const [BoxShadow(color: Color(0x33000000), blurRadius: 24, offset: Offset(0, -6))],
      ),
      child: Center(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 440),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Text('أهلاً بك',
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.bold)),
            const SizedBox(height: 8),
            Text(
              available
                  ? 'سجّل الدخول بحساب Google لحفظ تقدمك في الأذكار باسمك.'
                  : 'تسجيل الدخول عبر Firebase غير مفعّل بعد. أضف ملف google-services.json أو تابع بدون حساب.',
              textAlign: TextAlign.center,
              style: TextStyle(color: scheme.onSurfaceVariant, height: 1.5),
            ),
            const SizedBox(height: 24),
            FilledButton(
              onPressed: (busy || !available) ? null : onSignIn,
              style: FilledButton.styleFrom(
                minimumSize: const Size.fromHeight(56),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
                textStyle: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
              ),
              child: Row(mainAxisSize: MainAxisSize.min, children: [
                Container(
                  width: 30,
                  height: 30,
                  decoration: const BoxDecoration(color: Colors.white, shape: BoxShape.circle),
                  alignment: Alignment.center,
                  child: busy
                      ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                      : const GoogleMark(size: 18),
                ),
                const SizedBox(width: 12),
                const Text('الدخول بحساب Google'),
              ]),
            ),
            AnimatedSize(
              duration: const Duration(milliseconds: 250),
              alignment: Alignment.topCenter,
              child: error == null
                  ? const SizedBox(width: double.infinity)
                  : Padding(
                      padding: const EdgeInsets.only(top: 14),
                      child: Container(
                        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
                        decoration: BoxDecoration(
                          color: scheme.errorContainer,
                          borderRadius: BorderRadius.circular(14),
                        ),
                        child: Row(children: [
                          Icon(Icons.error_outline_rounded, size: 20, color: scheme.onErrorContainer),
                          const SizedBox(width: 10),
                          Expanded(child: Text(error!, style: TextStyle(color: scheme.onErrorContainer))),
                        ]),
                      ),
                    ),
            ),
            const SizedBox(height: 18),
            Row(children: [
              const Expanded(child: Divider()),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12),
                child: Text('أو', style: TextStyle(color: scheme.onSurfaceVariant)),
              ),
              const Expanded(child: Divider()),
            ]),
            const SizedBox(height: 18),
            OutlinedButton.icon(
              onPressed: onGuest,
              icon: const Icon(Icons.person_outline_rounded),
              label: const Text('المتابعة بدون حساب'),
              style: OutlinedButton.styleFrom(
                minimumSize: const Size.fromHeight(52),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
              ),
            ),
            const SizedBox(height: 14),
            Text('يمكنك ربط حسابك لاحقاً من الإعدادات',
                textAlign: TextAlign.center, style: TextStyle(fontSize: 12, color: scheme.onSurfaceVariant)),
          ]),
        ),
      ),
    );
  }
}
