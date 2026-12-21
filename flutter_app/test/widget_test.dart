import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:noor_flutter/data/adhkar_data.dart';
import 'package:noor_flutter/features/auth/auth_service.dart';
import 'package:noor_flutter/features/auth/login_page.dart';
import 'package:noor_flutter/services/prayer_service.dart';

const _times = {
  'Fajr': '05:00',
  'Sunrise': '06:30',
  'Dhuhr': '12:00',
  'Asr': '15:30',
  'Maghrib': '18:00',
  'Isha': '19:30',
};

class _FakeAuth implements AuthGateway {
  _FakeAuth({this.available = true, this.error});

  @override
  final bool available;
  final String? error;
  var signIns = 0;

  @override
  AppUser? get current => null;

  @override
  Stream<AppUser?> get changes => Stream<AppUser?>.empty();

  @override
  Future<String?> signInWithGoogle() async {
    signIns++;
    return error;
  }

  @override
  Future<void> signOut() async {}
}

Widget _login(AuthGateway auth, VoidCallback onGuest) =>
    MaterialApp(home: Directionality(textDirection: TextDirection.rtl, child: LoginPage(auth: auth, onGuest: onGuest)));

void main() {
  test('next prayer is the first upcoming one', () {
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 13, 0));
    expect(next.key, 'Asr');
    expect(next.minutesLeft, 150);
  });

  test('next prayer wraps to tomorrow Fajr after Isha', () {
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 21, 0));
    expect(next.key, 'Fajr');
    expect(next.minutesLeft, 8 * 60);
  });

  test('adhkar ids are unique and targets positive', () {
    final all = adhkar.values.expand((e) => e).toList();
    expect(all.map((d) => d.id).toSet().length, all.length);
    expect(all.every((d) => d.target > 0), isTrue);
  });

  test('12 hour display and countdown seconds', () {
    expect(display12('13:00'), '1:00 م');
    expect(display12('00:05'), '12:05 ص');
    final next = nextPrayer(_times, DateTime(2026, 12, 13, 11, 59, 30));
    expect(secondsUntil(next, DateTime(2026, 12, 13, 11, 59, 30)), 30);
  });

  test('auth errors are translated and cancellation is silent', () {
    expect(friendlyAuthError('network-request-failed'), contains('الإنترنت'));
    expect(friendlyAuthError('operation-not-allowed'), contains('Firebase'));
    expect(friendlyAuthError('something-else'), contains('something-else'));
    expect(isCancelledSignIn('canceled'), isTrue);
    expect(isCancelledSignIn('network-request-failed'), isFalse);
  });

  testWidgets('login page signs in with Google', (tester) async {
    final auth = _FakeAuth();
    await tester.pumpWidget(_login(auth, () {}));
    await tester.tap(find.text('الدخول بحساب Google'));
    await tester.pump();
    expect(auth.signIns, 1);
  });

  testWidgets('login page shows the sign-in error', (tester) async {
    await tester.pumpWidget(_login(_FakeAuth(error: 'تعذر الاتصال بالإنترنت'), () {}));
    await tester.tap(find.text('الدخول بحساب Google'));
    await tester.pump();
    expect(find.text('تعذر الاتصال بالإنترنت'), findsOneWidget);
  });

  testWidgets('without Firebase setup the button is disabled and guest mode works', (tester) async {
    final auth = _FakeAuth(available: false);
    var guest = false;
    await tester.pumpWidget(_login(auth, () => guest = true));
    expect(find.textContaining('غير مفعّل'), findsOneWidget);
    await tester.tap(find.text('الدخول بحساب Google'), warnIfMissed: false);
    await tester.pump();
    expect(auth.signIns, 0);
    await tester.tap(find.text('المتابعة بدون حساب'));
    expect(guest, isTrue);
  });
}
