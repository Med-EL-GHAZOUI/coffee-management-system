import 'dart:convert';

import 'package:cafe_mobile/database/local_store.dart';
import 'package:cafe_mobile/features/orders/order_draft.dart';
import 'package:cafe_mobile/services/api_client.dart';
import 'package:cafe_mobile/synchronization/sync_engine.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:sqflite_common_ffi/sqflite_ffi.dart';

class _Offline extends ApiClient {
  _Offline() : super(_Memory());
  @override
  Future<dynamic> post(String path, [Object? body]) async => throw OfflineException();
}

class _Memory implements TokenStore {
  String? value;
  @override
  Future<String?> read() async => value;
  @override
  Future<void> write(String? refreshToken) async => value = refreshToken;
}

void main() {
  sqfliteFfiInit();

  Future<LocalStore> open() async => LocalStore(await databaseFactoryFfi.openDatabase(inMemoryDatabasePath,
      options: OpenDatabaseOptions(version: 1, onCreate: LocalStore.create, singleInstance: false)));

  test('une commande hors ligne est mise en file puis retirée une fois appliquée', () async {
    final store = await open();
    final message = await submitOrder(_Offline(), store, [
      OrderLine('p1', quantity: 2),
      OrderLine('p1', supplementIds: ['s1'], note: 'sans sucre'),
    ], tableId: 't1');
    expect(message, contains('Hors ligne'));
    expect(await store.pending(), hasLength(1));
    final payload = jsonDecode((await store.pending()).first['payload'] as String);
    expect(payload['items'], [
      {'productId': 'p1', 'quantity': 2},
      {'productId': 'p1', 'quantity': 1, 'supplementIds': ['s1'], 'note': 'sans sucre'},
    ]);

    final engine = SyncEngine(store, (body) async {
      final operations = (body as Map)['operations'] as List;
      return [
        {'operationId': operations.first['operationId'], 'outcome': 'APPLIED'}
      ];
    });
    expect(await engine.flush(), 0);
  });

  test('une opération refusée reste visible avec son motif', () async {
    final store = await open();
    await store.enqueue('PAY', 'o1', {'amount': 1});
    final engine = SyncEngine(store, (body) async {
      final operations = (body as Map)['operations'] as List;
      return [
        {'operationId': operations.first['operationId'], 'outcome': 'REJECTED', 'error': 'caisse'}
      ];
    });
    expect(await engine.flush(), 1);
    expect((await store.pending()).first['error'], 'caisse');
  });
}
