import 'dart:async';

import 'package:flutter/material.dart';

import '../../state/app_state.dart';
import '../shell/noor_shell.dart';
import 'auth_service.dart';
import 'login_page.dart';

class AuthGate extends StatefulWidget {
  const AuthGate({super.key, required this.auth, required this.state});
  final AuthGateway auth;
  final AppState state;

  @override
  State<AuthGate> createState() => _AuthGateState();
}

class _AuthGateState extends State<AuthGate> {
  late AppUser? _user = widget.auth.current;
  var _guest = false;
  StreamSubscription<AppUser?>? _subscription;

  @override
  void initState() {
    super.initState();
    widget.state.useAccount(_user?.uid);
    _subscription = widget.auth.changes.listen((user) {
      widget.state.useAccount(user?.uid);
      if (!mounted) return;
      setState(() {
        _user = user;
        if (user != null) _guest = false;
      });
    });
  }

  @override
  void dispose() {
    _subscription?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (_user != null || _guest) {
      return NoorShell(
        state: widget.state,
        auth: widget.auth,
        user: _user,
        onLogin: () => setState(() => _guest = false),
      );
    }
    return LoginPage(auth: widget.auth, onGuest: () => setState(() => _guest = true));
  }
}
