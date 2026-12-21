import 'package:flutter/material.dart';

import 'app.dart';
import 'features/auth/auth_service.dart';
import 'state/app_state.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final state = AppState();
  await state.load();
  final auth = await FirebaseAuthGateway.create();
  runApp(NoorApp(state: state, auth: auth));
}
