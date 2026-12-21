import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:flutter/foundation.dart' show kIsWeb;
import 'package:google_sign_in/google_sign_in.dart';

class AppUser {
  const AppUser({required this.uid, this.name, this.email, this.photoUrl});
  final String uid;
  final String? name;
  final String? email;
  final String? photoUrl;
}

abstract class AuthGateway {
  bool get available;
  AppUser? get current;
  Stream<AppUser?> get changes;
  Future<String?> signInWithGoogle();
  Future<void> signOut();
}

bool isCancelledSignIn(String code) =>
    code == 'canceled' || code == 'web-context-canceled' || code == 'popup-closed-by-user';

String friendlyAuthError(String code) => switch (code) {
      'network-request-failed' => 'تعذر الاتصال بالإنترنت',
      'account-exists-with-different-credential' => 'هذا البريد مسجل بطريقة دخول أخرى',
      'user-disabled' => 'تم تعطيل هذا الحساب',
      'operation-not-allowed' => 'تسجيل الدخول بجوجل غير مفعّل في Firebase',
      'invalid-api-key' || 'app-not-authorized' => 'إعدادات Firebase غير صحيحة، راجع ملف google-services.json',
      _ => 'تعذر تسجيل الدخول ($code)',
    };

String friendlyGoogleError(GoogleSignInException e) => switch (e.code) {
      GoogleSignInExceptionCode.clientConfigurationError =>
        'إعدادات Google ناقصة: حدّث google-services.json بعد إضافة SHA-1 وتفعيل Google في Firebase',
      GoogleSignInExceptionCode.unknownError =>
        'تعذر تسجيل الدخول بجوجل، تأكد من SHA-1 وملف google-services.json (${e.description ?? e.code.name})',
      _ => 'تعذر تسجيل الدخول (${e.code.name})',
    };

class FirebaseAuthGateway implements AuthGateway {
  FirebaseAuthGateway._(this._auth);
  final FirebaseAuth? _auth;

  static Future<FirebaseAuthGateway> create() async {
    try {
      if (Firebase.apps.isEmpty) await Firebase.initializeApp();
      return FirebaseAuthGateway._(FirebaseAuth.instance);
    } catch (_) {
      return FirebaseAuthGateway._(null);
    }
  }

  AppUser? _map(User? user) =>
      user == null ? null : AppUser(uid: user.uid, name: user.displayName, email: user.email, photoUrl: user.photoURL);

  @override
  bool get available => _auth != null;

  @override
  AppUser? get current => _map(_auth?.currentUser);

  @override
  Stream<AppUser?> get changes => _auth?.authStateChanges().map(_map) ?? Stream<AppUser?>.empty();

  var _googleReady = false;

  Future<void> _initGoogle() async {
    if (_googleReady) return;
    await GoogleSignIn.instance.initialize();
    _googleReady = true;
  }

  @override
  Future<String?> signInWithGoogle() async {
    final auth = _auth;
    if (auth == null) return 'Firebase غير مفعّل بعد، أضف ملف google-services.json';
    try {
      if (kIsWeb) {
        await auth.signInWithPopup(GoogleAuthProvider());
      } else {
        await _initGoogle();
        final account = await GoogleSignIn.instance.authenticate();
        final idToken = account.authentication.idToken;
        if (idToken == null) return 'تعذر الحصول على بيانات الدخول من جوجل';
        await auth.signInWithCredential(GoogleAuthProvider.credential(idToken: idToken));
      }
      return null;
    } on GoogleSignInException catch (e) {
      final cancelled = e.code == GoogleSignInExceptionCode.canceled || e.code == GoogleSignInExceptionCode.interrupted;
      return cancelled ? null : friendlyGoogleError(e);
    } on FirebaseAuthException catch (e) {
      return isCancelledSignIn(e.code) ? null : friendlyAuthError(e.code);
    } catch (e) {
      return 'تعذر تسجيل الدخول: $e';
    }
  }

  @override
  Future<void> signOut() async {
    if (!kIsWeb && _googleReady) {
      try {
        await GoogleSignIn.instance.signOut();
      } catch (_) {}
    }
    await _auth?.signOut();
  }
}
