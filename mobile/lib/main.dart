import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path/path.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:sqflite/sqflite.dart';

import 'core/theme.dart';
import 'database/local_store.dart';
import 'features/auth/login_screen.dart';
import 'features/home/home_shell.dart';
import 'providers/providers.dart';
import 'services/api_client.dart';

class SecureTokenStore implements TokenStore {
  static const _storage = FlutterSecureStorage();
  static const _key = 'refreshToken';

  @override
  Future<String?> read() => _storage.read(key: _key);

  @override
  Future<void> write(String? refreshToken) => _storage.write(key: _key, value: refreshToken);
}

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final preferences = await SharedPreferences.getInstance();
  final database = await openDatabase(join(await getDatabasesPath(), 'cafe.db'),
      version: 1, onCreate: LocalStore.create);
  final api = ApiClient(SecureTokenStore())
    // 10.0.2.2 désigne le PC hôte depuis l'émulateur Android.
    ..baseUrl = preferences.getString('server') ?? 'http://10.0.2.2:8080';
  runApp(ProviderScope(
    overrides: [
      apiProvider.overrideWithValue(api),
      storeProvider.overrideWithValue(LocalStore(database)),
    ],
    child: CafeApp(preferences: preferences),
  ));
}

class CafeApp extends ConsumerStatefulWidget {
  const CafeApp({super.key, required this.preferences});
  final SharedPreferences preferences;

  @override
  ConsumerState<CafeApp> createState() => _CafeAppState();
}

class _CafeAppState extends ConsumerState<CafeApp> {
  bool? _signedIn;

  @override
  void initState() {
    super.initState();
    _restore();
  }

  Future<void> _restore() async {
    var restored = false;
    try {
      restored = await ref.read(apiProvider).restore();
    } on ApiException {
      // Serveur injoignable au démarrage : la connexion sera redemandée.
    }
    if (mounted) setState(() => _signedIn = restored);
  }

  Future<void> _onLogin() async {
    await widget.preferences.setString('server', ref.read(apiProvider).baseUrl);
    setState(() => _signedIn = true);
  }

  Future<void> _onLogout() async {
    await ref.read(apiProvider).logout();
    await ref.read(storeProvider).clearCache();
    setState(() => _signedIn = false);
  }

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'Café Manager',
        theme: cafeTheme,
        debugShowCheckedModeBanner: false,
        locale: const Locale('fr'),
        supportedLocales: const [Locale('fr')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        home: switch (_signedIn) {
          null => const Scaffold(body: Center(child: CircularProgressIndicator())),
          false => LoginScreen(server: ref.read(apiProvider).baseUrl, onLogin: _onLogin),
          true => HomeShell(onLogout: _onLogout),
        },
      );
}
