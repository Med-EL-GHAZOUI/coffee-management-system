import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path/path.dart';
import 'package:sqflite/sqflite.dart';

import 'core/theme.dart';
import 'database/local_store.dart';
import 'features/auth/login_screen.dart';
import 'features/home/home_shell.dart';
import 'providers/providers.dart';
import 'services/api_client.dart';

/// Accès par Tailscale Funnel : la même adresse au café comme à distance.
const serverUrl = 'https://cafe.tail15327e.ts.net';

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
  final database = await openDatabase(join(await getDatabasesPath(), 'cafe.db'),
      version: 1, onCreate: LocalStore.create);
  final api = ApiClient(SecureTokenStore())..baseUrl = serverUrl;
  runApp(ProviderScope(
    overrides: [
      apiProvider.overrideWithValue(api),
      storeProvider.overrideWithValue(LocalStore(database)),
    ],
    child: const CafeApp(),
  ));
}

class CafeApp extends ConsumerStatefulWidget {
  const CafeApp({super.key});

  @override
  ConsumerState<CafeApp> createState() => _CafeAppState();
}

class _CafeAppState extends ConsumerState<CafeApp> {
  static const _userKey = 'session:user';
  final _navigator = GlobalKey<NavigatorState>();
  bool? _signedIn;

  @override
  void initState() {
    super.initState();
    _restore();
  }

  /// Avec une session enregistrée, l'application s'ouvre sans attendre le serveur.
  Future<void> _restore() async {
    final api = ref.read(apiProvider);
    final store = ref.read(storeProvider);
    api.onUser = (user) => store.cache(_userKey, user);
    api.onSessionExpired = _onExpired;
    var restored = false;
    try {
      final cached = await store.cached(_userKey);
      restored = cached == null
          ? await api.restore()
          : await api.resume(Map<String, dynamic>.from(cached as Map));
    } on ApiException {
      // Serveur injoignable au démarrage : la connexion sera redemandée.
    }
    if (mounted) setState(() => _signedIn = restored);
  }

  Future<void> _onExpired() async {
    await ref.read(storeProvider).clearCache();
    if (!mounted) return;
    _navigator.currentState?.popUntil((route) => route.isFirst);
    setState(() => _signedIn = false);
  }

  Future<void> _onLogin() async => setState(() => _signedIn = true);

  Future<void> _onLogout() async {
    await ref.read(apiProvider).logout();
    await ref.read(storeProvider).clearCache();
    setState(() => _signedIn = false);
  }

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'Dos Olivos',
        navigatorKey: _navigator,
        theme: cafeTheme,
        debugShowCheckedModeBanner: false,
        locale: const Locale('fr'),
        supportedLocales: const [Locale('fr')],
        localizationsDelegates: GlobalMaterialLocalizations.delegates,
        home: switch (_signedIn) {
          null => const _Splash(),
          false => LoginScreen(onLogin: _onLogin),
          true => HomeShell(onLogout: _onLogout),
        },
      );
}

/// Prolonge l'écran de démarrage Android : même fond, même logo au même endroit.
class _Splash extends StatelessWidget {
  const _Splash();

  @override
  Widget build(BuildContext context) => Scaffold(
        body: Stack(alignment: Alignment.center, children: [
          Image.asset('assets/logo.png', width: 192, height: 192),
          const Align(
            alignment: Alignment(0, 0.6),
            child: SizedBox.square(dimension: 28, child: CircularProgressIndicator(strokeWidth: 3)),
          ),
        ]),
      );
}
