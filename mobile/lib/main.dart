import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path/path.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:sqflite/sqflite.dart';

import 'core/theme.dart';
import 'database/local_store.dart';
import 'features/auth/login_screen.dart';
import 'features/dashboard/dashboard_screen.dart';
import 'features/notifications/notifications_screen.dart';
import 'features/orders/orders_screen.dart';
import 'features/profile/profile_screen.dart';
import 'features/stock/stock_screen.dart';
import 'providers/providers.dart';
import 'services/api_client.dart';
import 'services/realtime.dart';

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
        home: switch (_signedIn) {
          null => const Scaffold(body: Center(child: CircularProgressIndicator())),
          false => LoginScreen(server: ref.read(apiProvider).baseUrl, onLogin: _onLogin),
          true => HomeShell(onLogout: _onLogout),
        },
      );
}

class HomeShell extends ConsumerStatefulWidget {
  const HomeShell({super.key, required this.onLogout});
  final Future<void> Function() onLogout;

  @override
  ConsumerState<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends ConsumerState<HomeShell> {
  int _index = 0;
  Timer? _timer;
  Realtime? _realtime;

  @override
  void initState() {
    super.initState();
    final api = ref.read(apiProvider);
    _realtime = Realtime(
      baseUrl: api.baseUrl,
      token: () => api.accessToken,
      permissions: List<String>.from(api.user?['permissions'] ?? const []),
      onSignal: () => ref.read(revisionProvider.notifier).bump(),
    )..connect();
    // Rejoue la file ; sert aussi de repli si le WebSocket est coupé.
    _timer = Timer.periodic(const Duration(seconds: 20), (_) => _synchronize());
    _synchronize();
  }

  Future<void> _synchronize() async {
    try {
      await ref.read(syncProvider).flush();
    } on ApiException {
      // Nouvel essai au prochain cycle.
    }
    if (mounted) ref.read(revisionProvider.notifier).bump();
  }

  @override
  void dispose() {
    _timer?.cancel();
    _realtime?.close();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = ref.watch(apiProvider);
    final pages = [
      (Icons.home_outlined, 'Accueil', const DashboardScreen() as Widget),
      (Icons.receipt_long_outlined, 'Commandes', const OrdersScreen()),
      if (api.can('STOCK_MANAGE') || api.can('REPORT_VIEW'))
        (Icons.inventory_2_outlined, 'Stocks', const StockScreen()),
      (Icons.notifications_outlined, 'Alertes', const NotificationsScreen()),
      (Icons.person_outline, 'Profil', ProfileScreen(onLogout: widget.onLogout)),
    ];
    return Scaffold(
      appBar: AppBar(title: Text(pages[_index].$2)),
      body: pages[_index].$3,
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (i) => setState(() => _index = i),
        destinations: [for (final p in pages) NavigationDestination(icon: Icon(p.$1), label: p.$2)],
      ),
    );
  }
}
