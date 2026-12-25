import 'package:cafe_mobile/core/theme.dart';
import 'package:cafe_mobile/database/local_store.dart';
import 'package:cafe_mobile/features/auth/login_screen.dart';
import 'package:cafe_mobile/features/home/home_shell.dart';
import 'package:cafe_mobile/providers/providers.dart';
import 'package:cafe_mobile/services/api_client.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

class _Tokens implements TokenStore {
  @override
  Future<String?> read() async => null;
  @override
  Future<void> write(String? refreshToken) async {}
}

/// Base en mémoire : les tests d'écran ne peuvent pas attendre sqflite.
class _Store implements LocalStore {
  @override
  Future<void> cache(String name, Object? content) async {}
  @override
  Future<dynamic> cached(String name) async => null;
  @override
  Future<String> deviceId() async => 'appareil';
  @override
  Future<List<Map<String, Object?>>> pending() async => [];
  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

const _long = 'Un nom vraiment très long pour vérifier la mise en page';
const _data = <String, dynamic>{
  '/api/categories': [
    {'id': 'c', 'name': 'Cafés', 'position': 1, 'active': true}
  ],
  '/api/products': [
    {
      'id': 'p',
      'categoryId': 'c',
      'categoryName': 'Cafés',
      'name': _long,
      'salePrice': 12,
      'currentPrice': 12,
      'available': true,
      'imageUrl': null,
      'variants': [
        {'id': 'v', 'name': 'Grand', 'priceDelta': 3, 'active': true}
      ]
    }
  ],
  '/api/supplements': [
    {'id': 's', 'name': 'Lait', 'price': 2, 'active': true}
  ],
  '/api/tables': [
    {'id': 't', 'tableNumber': '1', 'capacity': 4, 'area': 'Terrasse', 'status': 'RESERVED'}
  ],
  '/api/orders/open': [
    {
      'id': 'o',
      'orderNumber': 7,
      'status': 'PENDING',
      'paymentStatus': 'UNPAID',
      'total': 12,
      'remaining': 12,
      'items': [
        {'quantity': 1, 'productName': _long, 'note': 'sans sucre'}
      ]
    }
  ],
  '/api/inventory/ingredients': [
    {'id': 'i', 'name': _long, 'unit': 'kg', 'currentQuantity': 1, 'minimumQuantity': 2, 'low': true}
  ],
  '/api/suppliers': [
    {'id': 'f', 'name': _long, 'phone': '0600000000', 'email': null}
  ],
  '/api/purchases': [
    {'id': 'a', 'supplier': _long, 'total': 100, 'status': 'ORDERED', 'invoicePaid': false}
  ],
  '/api/expenses': [
    {'category': 'Loyer', 'description': _long, 'amount': 5000, 'date': '2026-12-01', 'user': 'A'}
  ],
  '/api/users': [
    {'id': 'u', 'fullName': _long, 'username': 'a', 'roles': ['ADMIN'], 'active': true}
  ],
  '/api/notifications': [
    {'id': 'n', 'message': _long, 'read': false}
  ],
  '/api/cash/current': {'session': null, 'expectedAmount': 0},
  '/api/reports/dashboard': {
    'today': {'revenue': 1234567.5, 'orders': 3, 'averageBasket': 20, 'expenses': 10},
    'previousDayRevenue': 100,
    'ordersInProgress': 1,
    'occupiedTables': 1,
    'availableTables': 3,
    'lowStock': 1,
    'lastSevenDays': [
      {'day': '2026-12-22', 'revenue': 50},
      {'day': '2026-12-23', 'revenue': 100}
    ],
    'topProducts': [
      {'name': _long, 'quantity': 4, 'amount': 48}
    ],
  },
  '/api/reports/summary': {
    'revenue': 100,
    'orders': 2,
    'averageBasket': 50,
    'expenses': 200,
    'costOfGoods': 20,
    'estimatedProfit': -120
  },
};

class _Api extends ApiClient {
  _Api(List<String> permissions) : super(_Tokens()) {
    baseUrl = 'http://serveur.test';
    user = {'fullName': 'Admin', 'username': 'admin', 'roles': ['ADMIN'], 'permissions': permissions};
  }
  @override
  Future<dynamic> get(String path) async => _data[path.split('?').first] ?? const [];
  @override
  Future<dynamic> post(String path, [Object? body]) async => const [];
  @override
  Future<bool> reachable([String? url]) async => true;
}

const _all = [
  'REPORT_VIEW', 'ORDER_CREATE', 'ORDER_PREPARE', 'ORDER_CANCEL', 'PAYMENT_PROCESS', 'CASH_MANAGE',
  'PRODUCT_MANAGE', 'TABLE_MANAGE', 'STOCK_MANAGE', 'SUPPLIER_MANAGE', 'EXPENSE_MANAGE', 'USER_MANAGE',
];

Widget _app(Widget home, ApiClient api) => ProviderScope(
      overrides: [apiProvider.overrideWithValue(api), storeProvider.overrideWithValue(_Store())],
      child: MaterialApp(
          theme: cafeTheme,
          locale: const Locale('fr'),
          supportedLocales: const [Locale('fr')],
          localizationsDelegates: GlobalMaterialLocalizations.delegates,
          home: home),
    );

Future<void> _phone(WidgetTester tester) async {
  tester.view.physicalSize = const Size(360, 720);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
}

/// Laisse passer les chargements sans attendre la fin des animations en boucle.
Future<void> _settle(WidgetTester tester) async {
  for (var i = 0; i < 8; i++) {
    await tester.pump(const Duration(milliseconds: 100));
  }
}

Future<void> _openMenu(WidgetTester tester, String entry) async {
  tester.state<ScaffoldState>(find.byType(Scaffold).first).openDrawer();
  await _settle(tester);
  final target = find.descendant(of: find.byType(Drawer), matching: find.text(entry));
  await tester.scrollUntilVisible(target, 100,
      scrollable: find.descendant(of: find.byType(Drawer), matching: find.byType(Scrollable)).first);
  await tester.ensureVisible(target);
  await _settle(tester);
  await tester.tap(target);
  await _settle(tester);
}

void main() {
  testWidgets('chaque page du menu s’affiche sur un petit téléphone', (tester) async {
    await _phone(tester);
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(_all)));
    await _settle(tester);
    for (final page in const [
      'Point de vente', 'Commandes', 'Tables', 'Produits', 'Catégories', 'Suppléments', 'Config. tables',
      'Stocks', 'Fournisseurs', 'Achats', 'Dépenses', 'Employés', 'Rapports', 'Paramètres', 'Dashboard',
    ]) {
      await _openMenu(tester, page);
      expect(tester.takeException(), isNull, reason: page);
      expect(find.widgetWithText(AppBar, page), findsOneWidget);
    }
    await tester.pumpWidget(const SizedBox());
  });

  // Trois colonnes à cette largeur : les cartes sont les plus étroites.
  testWidgets('les cartes tiennent sur un téléphone de 411 de large', (tester) async {
    tester.view.physicalSize = const Size(411, 914);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(_all)));
    await _settle(tester);
    for (final page in const ['Point de vente', 'Tables']) {
      await _openMenu(tester, page);
      expect(tester.takeException(), isNull, reason: page);
    }
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('une vente avec taille arrive dans la commande', (tester) async {
    await _phone(tester);
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(_all)));
    await _settle(tester);
    await _openMenu(tester, 'Point de vente');
    await tester.tap(find.text(_long));
    await _settle(tester);
    await tester.tap(find.text('Grand'));
    await _settle(tester);
    await tester.tap(find.textContaining('Voir la commande (1) · 15.00 MAD'));
    await _settle(tester);
    expect(find.textContaining('(Grand)'), findsOneWidget);
    expect(find.text('Encaisser en espèces'), findsOneWidget);
    expect(tester.takeException(), isNull);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('les formulaires et le menu respectent les droits', (tester) async {
    await _phone(tester);
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(_all)));
    await _settle(tester);
    await _openMenu(tester, 'Produits');
    await tester.tap(find.byType(FloatingActionButton));
    await _settle(tester);
    expect(find.text('Enregistrer', skipOffstage: false), findsOneWidget);
    expect(tester.takeException(), isNull);

    await tester.pumpWidget(const SizedBox());
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(const ['ORDER_CREATE'])));
    await _settle(tester);
    tester.state<ScaffoldState>(find.byType(Scaffold).first).openDrawer();
    await _settle(tester);
    expect(find.text('Employés'), findsNothing);
    expect(find.text('Catalogue'), findsNothing);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('la feuille d’actions d’un produit sans photo', (tester) async {
    await _phone(tester);
    await tester.pumpWidget(_app(HomeShell(onLogout: () async {}), _Api(_all)));
    await _settle(tester);
    await _openMenu(tester, 'Produits');
    await tester.tap(find.text(_long));
    await _settle(tester);
    for (final label in const ['Modifier', 'Photo', 'Recette', 'Supprimer']) {
      expect(find.text(label), findsOneWidget);
    }
    expect(find.text('Retirer la photo'), findsNothing);
    expect(tester.takeException(), isNull);
    await tester.pumpWidget(const SizedBox());
  });

  testWidgets('écran de connexion', (tester) async {
    await _phone(tester);
    await tester.pumpWidget(
        _app(LoginScreen(onLogin: () async {}), _Api(const [])));
    await _settle(tester);
    expect(find.text('Se connecter'), findsOneWidget);
    expect(find.text('Serveur'), findsNothing);
    expect(tester.takeException(), isNull);
  });

  test('une adresse sans « http » est complétée', () {
    expect(ApiClient.normalize(' cafe.reseau.ts.net/ '), 'https://cafe.reseau.ts.net');
    expect(ApiClient.normalize('192.168.1.10:8080'), 'http://192.168.1.10:8080');
  });
}
