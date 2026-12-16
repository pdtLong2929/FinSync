import 'package:flutter/material.dart';
import 'core/api_client.dart';
import 'screens/auth_screen.dart';
import 'screens/home_shell.dart';

void main() {
  runApp(FinSyncFlutterApp());
}

class FinSyncFlutterApp extends StatefulWidget {
  FinSyncFlutterApp({
    super.key,
    FinSyncApiClient? apiClient,
  }) : apiClient = apiClient ?? FinSyncApiClient();

  final FinSyncApiClient apiClient;

  @override
  State<FinSyncFlutterApp> createState() => _FinSyncFlutterAppState();
}

class _FinSyncFlutterAppState extends State<FinSyncFlutterApp> {
  bool _authenticated = false;

  @override
  void initState() {
    super.initState();
    _authenticated = widget.apiClient.isAuthenticated;
  }

  @override
  Widget build(BuildContext context) {
    final theme = ThemeData(
      useMaterial3: true,
      scaffoldBackgroundColor: const Color(0xFFECEBFD),
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xFF6255CD),
        surface: const Color(0xFFFFFFFF),
      ),
      appBarTheme: const AppBarTheme(
        backgroundColor: Color(0xFFECEBFD),
        foregroundColor: Color(0xFF100D30),
        elevation: 0,
      ),
    );

    return MaterialApp(
      title: 'FinSync',
      debugShowCheckedModeBanner: false,
      theme: theme,
      home: _authenticated
          ? HomeShell(
              api: widget.apiClient,
              onSignOut: () {
                widget.apiClient.clearSession();
                setState(() => _authenticated = false);
              },
            )
          : AuthScreen(
              api: widget.apiClient,
              onAuthenticated: () => setState(() => _authenticated = true),
            ),
    );
  }
}
