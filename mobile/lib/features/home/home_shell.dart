import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/theme.dart';
import '../../providers/providers.dart';
import '../../services/api_client.dart';
import '../../services/realtime.dart';
import '../dashboard/dashboard_screen.dart';
import '../management/management.dart';
import '../notifications/notifications_screen.dart';
import '../orders/new_order_screen.dart';
import '../orders/orders_screen.dart';
import '../reports/reports_screen.dart';
import '../settings/settings_screen.dart';
import '../tables/tables_screen.dart';

class _Page {
  const _Page(this.title, this.icon, this.allowed, this.build);
  final String title;
  final IconData icon;
  final bool allowed;
  final Widget Function() build;
}

/// Menu latéral : mêmes entrées et mêmes groupes que le desktop.
class HomeShell extends ConsumerStatefulWidget {
  const HomeShell({super.key, required this.onLogout});
  final Future<void> Function() onLogout;

  @override
  ConsumerState<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends ConsumerState<HomeShell> {
  String? _current;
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

  /// Les groupes du menu ; un nom vide désigne des entrées simples.
  List<(String, IconData, List<_Page>)> _sections() {
    final api = ref.watch(apiProvider);
    final can = api.can;
    final management = Management(ref);
    return [
      ('', Icons.dashboard_outlined, [
        _Page('Dashboard', Icons.dashboard_outlined, can('REPORT_VIEW'), () => const DashboardScreen()),
      ]),
      ('Vente', Icons.shopping_cart_outlined, [
        _Page('Point de vente', Icons.point_of_sale, can('ORDER_CREATE'), () => const PosScreen()),
        _Page('Commandes', Icons.assignment_outlined, true, () => const OrdersScreen()),
        _Page('Tables', Icons.table_restaurant_outlined, true, () => const TablesScreen()),
      ]),
      ('Catalogue', Icons.local_cafe_outlined, [
        _Page('Produits', Icons.local_drink_outlined, can('PRODUCT_MANAGE'), management.products),
        _Page('Catégories', Icons.label_outline, can('PRODUCT_MANAGE'), management.categories),
        _Page('Suppléments', Icons.add_circle_outline, can('PRODUCT_MANAGE'), management.supplements),
        _Page('Config. tables', Icons.tune, can('TABLE_MANAGE'), management.tableSetup),
      ]),
      ('Stock et achats', Icons.local_shipping_outlined, [
        _Page('Stocks', Icons.inventory_2_outlined, can('STOCK_MANAGE') || can('REPORT_VIEW'),
            () => management.stock(editable: can('STOCK_MANAGE'))),
        _Page('Fournisseurs', Icons.store_outlined, can('SUPPLIER_MANAGE'), management.suppliers),
        _Page('Achats', Icons.shopping_bag_outlined, can('SUPPLIER_MANAGE'), management.purchases),
      ]),
      ('Gestion', Icons.work_outline, [
        _Page('Dépenses', Icons.credit_card, can('EXPENSE_MANAGE'), management.expenses),
        _Page('Employés', Icons.group_outlined, can('USER_MANAGE'), management.employees),
        _Page('Rapports', Icons.bar_chart, can('REPORT_VIEW'), () => const ReportsScreen()),
      ]),
      ('', Icons.settings_outlined, [
        _Page('Paramètres', Icons.settings_outlined, true,
            () => SettingsScreen(onLogout: widget.onLogout)),
      ]),
    ];
  }

  Widget _entry(_Page page, String current, {bool indented = false}) => Padding(
        padding: EdgeInsets.only(left: indented ? 24 : 8, right: 8),
        child: ListTile(
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
          selected: page.title == current,
          selectedColor: Colors.white,
          selectedTileColor: cafePrimary,
          leading: Icon(page.icon),
          title: Text(page.title),
          onTap: () {
            setState(() => _current = page.title);
            Navigator.pop(context);
          },
        ),
      );

  @override
  Widget build(BuildContext context) {
    final sections = [
      for (final (name, icon, pages) in _sections())
        (name, icon, pages.where((p) => p.allowed).toList())
    ].where((s) => s.$3.isNotEmpty).toList();
    final pages = [for (final s in sections) ...s.$3];
    final page = pages.firstWhere((p) => p.title == _current, orElse: () => pages.first);
    final name = '${ref.watch(apiProvider).user?['fullName'] ?? ''}';
    final unread = (ref.watch(fetchProvider('/api/notifications')).valueOrNull?.data as List? ?? const [])
        .where((n) => n['read'] != true)
        .length;

    return Scaffold(
      appBar: AppBar(title: Text(page.title), actions: [
        IconButton(
          tooltip: 'Alertes',
          icon: Badge.count(
              count: unread, isLabelVisible: unread > 0, child: const Icon(Icons.notifications_outlined)),
          onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
              builder: (_) => Scaffold(
                  appBar: AppBar(title: const Text('Alertes')),
                  body: const NotificationsScreen()))),
        ),
      ]),
      drawer: Drawer(
        child: SafeArea(
          child: Column(children: [
            ListTile(
              leading: Image.asset('assets/logo.png', width: 32, height: 32),
              title: const Text('Dos Olivos',
                  style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold, color: cafePrimary)),
            ),
            Expanded(
              child: ListView(children: [
                for (final (title, icon, entries) in sections)
                  if (title.isEmpty)
                    for (final p in entries) _entry(p, page.title)
                  else
                    ExpansionTile(
                      initiallyExpanded: true,
                      shape: const Border(),
                      leading: Icon(icon),
                      title: Text(title),
                      children: [for (final p in entries) _entry(p, page.title, indented: true)],
                    ),
              ]),
            ),
            ListTile(
              leading: CircleAvatar(
                  backgroundColor: cafeTint,
                  foregroundColor: cafePrimary,
                  child: Text(name.isEmpty ? '?' : name[0].toUpperCase())),
              title: Text(name),
              trailing: IconButton(
                  tooltip: 'Se déconnecter',
                  icon: const Icon(Icons.logout),
                  onPressed: widget.onLogout),
            ),
          ]),
        ),
      ),
      body: KeyedSubtree(key: ValueKey(page.title), child: page.build()),
    );
  }
}
