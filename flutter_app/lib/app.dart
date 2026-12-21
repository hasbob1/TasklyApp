import 'package:flutter/material.dart';

import 'core/theme.dart';
import 'features/auth/auth_gate.dart';
import 'features/auth/auth_service.dart';
import 'state/app_state.dart';

class NoorApp extends StatelessWidget {
  const NoorApp({super.key, required this.state, required this.auth});
  final AppState state;
  final AuthGateway auth;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'نور',
      debugShowCheckedModeBanner: false,
      theme: buildNoorTheme(Brightness.light),
      darkTheme: buildNoorTheme(Brightness.dark),
      builder: (context, child) => Directionality(textDirection: TextDirection.rtl, child: child!),
      home: AuthGate(auth: auth, state: state),
    );
  }
}
