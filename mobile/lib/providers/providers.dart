import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../database/local_store.dart';
import '../services/api_client.dart';
import '../synchronization/sync_engine.dart';

final apiProvider = Provider<ApiClient>((ref) => throw UnimplementedError());
final storeProvider = Provider<LocalStore>((ref) => throw UnimplementedError());

final syncProvider = Provider<SyncEngine>((ref) {
  final api = ref.watch(apiProvider);
  return SyncEngine(ref.watch(storeProvider), (body) => api.post('/api/sync', body));
});

/// Incrémenté par le temps réel : les écrans se rechargent.
class Revision extends Notifier<int> {
  @override
  int build() => 0;
  void bump() => state++;
}

final revisionProvider = NotifierProvider<Revision, int>(Revision.new);

class Loaded {
  Loaded(this.data, {required this.offline});
  final dynamic data;
  final bool offline;
}

/// Lecture avec repli sur le dernier résultat connu quand le serveur est injoignable.
final fetchProvider = FutureProvider.autoDispose.family<Loaded, String>((ref, path) async {
  ref.watch(revisionProvider);
  final api = ref.watch(apiProvider);
  final store = ref.watch(storeProvider);
  try {
    final data = await api.get(path);
    await store.cache(path, data);
    return Loaded(data, offline: false);
  } on OfflineException {
    final cached = await store.cached(path);
    if (cached == null) rethrow;
    return Loaded(cached, offline: true);
  }
});
