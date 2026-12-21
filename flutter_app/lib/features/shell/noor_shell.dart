import 'package:flutter/material.dart';

import '../../state/app_state.dart';
import '../adhkar/adhkar_page.dart';
import '../auth/auth_service.dart';
import '../home/home_page.dart';
import '../settings/settings_page.dart';

class NoorShell extends StatelessWidget {
  const NoorShell({super.key, required this.state, required this.auth, required this.user, required this.onLogin});
  final AppState state;
  final AuthGateway auth;
  final AppUser? user;
  final VoidCallback onLogin;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: state,
      builder: (context, _) => Scaffold(
        body: SafeArea(
          child: IndexedStack(index: state.tab, children: [
            HomePage(state: state),
            AdhkarPage(state: state),
            SettingsPage(state: state, auth: auth, user: user, onLogin: onLogin),
          ]),
        ),
        bottomNavigationBar: NavigationBar(
          selectedIndex: state.tab,
          onDestinationSelected: state.goTo,
          destinations: const [
            NavigationDestination(icon: Icon(Icons.access_time), label: 'الصلاة'),
            NavigationDestination(icon: Icon(Icons.menu_book), label: 'الأذكار'),
            NavigationDestination(icon: Icon(Icons.settings), label: 'الإعدادات'),
          ],
        ),
      ),
    );
  }
}
