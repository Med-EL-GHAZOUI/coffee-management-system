import 'package:uuid/uuid.dart';

import '../../database/local_store.dart';
import '../../services/api_client.dart';

/// Une ligne de commande : deux préparations différentes d'un produit font deux lignes.
class OrderLine {
  OrderLine(this.productId, {this.supplementIds = const [], this.note = '', this.quantity = 1});
  final String productId;
  final List<String> supplementIds;
  final String note;
  int quantity;

  bool get isPlain => supplementIds.isEmpty && note.isEmpty;

  Map<String, Object> toJson() => {
        'productId': productId,
        'quantity': quantity,
        if (supplementIds.isNotEmpty) 'supplementIds': supplementIds,
        if (note.isNotEmpty) 'note': note,
      };
}

/// Envoie la commande, ou la met en file si le serveur est injoignable.
/// L'identifiant est fixé avant l'envoi : un renvoi ne crée pas de doublon.
Future<String> submitOrder(ApiClient api, LocalStore store, List<OrderLine> lines,
    {String? tableId}) async {
  final id = const Uuid().v4();
  final order = {
    'id': id,
    'orderType': tableId == null ? 'TAKE_AWAY' : 'DINE_IN',
    'tableId': tableId,
    'items': [for (final line in lines) line.toJson()],
  };
  try {
    final created = await api.post('/api/orders', order);
    return 'Commande #${created['orderNumber']} envoyée';
  } on OfflineException {
    await store.enqueue('CREATE_ORDER', id, order);
    return 'Hors ligne : commande mise en attente';
  }
}
