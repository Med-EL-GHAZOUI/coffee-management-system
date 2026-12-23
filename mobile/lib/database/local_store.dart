import 'dart:convert';

import 'package:sqflite/sqflite.dart';
import 'package:uuid/uuid.dart';

/// Cache de lecture et file des opérations en attente.
class LocalStore {
  LocalStore(this.db);
  final Database db;

  static Future<void> create(Database db, int version) async {
    await db.execute('create table cache(name text primary key, content text not null)');
    await db.execute('create table outbox(sequence integer primary key autoincrement, '
        'operation_id text unique not null, type text not null, order_id text, '
        'payload text not null, error text)');
  }

  Future<void> cache(String name, Object? content) => db.insert(
      'cache', {'name': name, 'content': jsonEncode(content)},
      conflictAlgorithm: ConflictAlgorithm.replace);

  Future<dynamic> cached(String name) async {
    final rows = await db.query('cache', where: 'name = ?', whereArgs: [name]);
    return rows.isEmpty ? null : jsonDecode(rows.first['content'] as String);
  }

  Future<String> deviceId() async {
    final existing = await cached('device');
    if (existing != null) return existing as String;
    final id = const Uuid().v4();
    await cache('device', id);
    return id;
  }

  Future<void> enqueue(String type, String orderId, Object payload) => db.insert('outbox', {
        'operation_id': const Uuid().v4(),
        'type': type,
        'order_id': orderId,
        'payload': jsonEncode(payload),
      });

  Future<List<Map<String, Object?>>> pending() => db.query('outbox', orderBy: 'sequence');

  Future<void> remove(String operationId) =>
      db.delete('outbox', where: 'operation_id = ?', whereArgs: [operationId]);

  Future<void> reject(String operationId, String error) => db.update('outbox', {'error': error},
      where: 'operation_id = ?', whereArgs: [operationId]);

  /// Efface les données mises en cache d'un utilisateur à la déconnexion.
  Future<void> clearCache() => db.delete('cache', where: 'name <> ?', whereArgs: ['device']);
}
