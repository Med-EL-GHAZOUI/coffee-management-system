import 'package:uuid/uuid.dart';

import '../../database/local_store.dart';
import '../../services/api_client.dart';

/// Envoie la commande, ou la met en file si le serveur est injoignable.
/// L'identifiant est fixé avant l'envoi : un renvoi ne crée pas de doublon.
Future<String> submitOrder(ApiClient api, LocalStore store, Map<String, int> quantities,
    {String? tableId}) async {
  final id = const Uuid().v4();
  final order = {
    'id': id,
    'orderType': tableId == null ? 'TAKE_AWAY' : 'DINE_IN',
    'tableId': tableId,
    'items': [
      for (final line in quantities.entries) {'productId': line.key, 'quantity': line.value}
    ],
  };
  try {
    final created = await api.post('/api/orders', order);
    return 'Commande #${created['orderNumber']} envoyée';
  } on OfflineException {
    await store.enqueue('CREATE_ORDER', id, order);
    return 'Hors ligne : commande mise en attente';
  }
}
