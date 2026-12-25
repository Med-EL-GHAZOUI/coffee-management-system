import 'dart:convert';

import '../database/local_store.dart';

typedef Transport = Future<dynamic> Function(Object body);

/// Envoie la file au serveur ; les opérations déjà reçues sont ignorées côté serveur.
class SyncEngine {
  SyncEngine(this.store, this.transport);
  final LocalStore store;
  final Transport transport;
  Future<int>? _running;

  /// Retourne le nombre d'opérations restantes (refusées comprises).
  Future<int> flush() => _running ??= _flush().whenComplete(() => _running = null);

  Future<int> _flush() async {
    final pending = await store.pending();
    if (pending.isEmpty) return 0;
    final results = await transport({
      'deviceId': await store.deviceId(),
      'deviceName': 'Mobile',
      'operations': [
        for (final p in pending.take(500))
          {
            'operationId': p['operation_id'],
            'type': p['type'],
            'orderId': p['order_id'],
            'payload': jsonDecode(p['payload'] as String),
          }
      ],
    });
    for (final result in results as List) {
      final id = result['operationId'] as String;
      if (result['outcome'] == 'REJECTED') {
        await store.reject(id, result['error'] as String? ?? 'Refusée');
      } else {
        await store.remove(id);
      }
    }
    return (await store.pending()).length;
  }
}
