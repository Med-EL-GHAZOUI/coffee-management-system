import 'package:uuid/uuid.dart';

import '../../database/local_store.dart';
import '../../services/api_client.dart';

/// Une ligne de commande : deux préparations différentes d'un produit font deux lignes.
class OrderLine {
  OrderLine(this.productId,
      {this.variantId, this.supplementIds = const [], this.note = '', this.quantity = 1});
  final String productId;
  final String? variantId;
  final List<String> supplementIds;
  final String note;
  int quantity;

  bool get isPlain => supplementIds.isEmpty && note.isEmpty;

  Map<String, Object> toJson() => {
        'productId': productId,
        'variantId': ?variantId,
        'quantity': quantity,
        if (supplementIds.isNotEmpty) 'supplementIds': supplementIds,
        if (note.isNotEmpty) 'note': note,
      };
}

/// Envoie la commande, ou la met en file si le serveur est injoignable.
/// L'identifiant est fixé avant l'envoi : un renvoi ne crée pas de doublon.
/// Avec [pay], la commande est aussitôt encaissée en espèces ; [estimate] sert hors ligne.
Future<String> submitOrder(ApiClient api, LocalStore store, List<OrderLine> lines,
    {required String tableId, String customerName = '', bool pay = false, num estimate = 0}) async {
  final id = const Uuid().v4();
  final order = {
    'id': id,
    'orderType': 'DINE_IN',
    'tableId': tableId,
    if (customerName.isNotEmpty) 'customerName': customerName,
    'items': [for (final line in lines) line.toJson()],
  };
  Map<String, Object> payment(num amount) =>
      {'amount': amount.toStringAsFixed(2), 'method': 'CASH', 'idempotencyKey': '$id-pay'};

  final dynamic created;
  try {
    created = await api.post('/api/orders', order);
  } on OfflineException {
    await store.enqueue('CREATE_ORDER', id, order);
    if (pay) await store.enqueue('PAY', id, payment(estimate));
    return 'Hors ligne : commande mise en attente';
  }
  final number = created['orderNumber'];
  if (!pay) return 'Commande #$number envoyée';

  final due = payment(created['remaining'] as num);
  try {
    await api.post('/api/orders/$id/payments', due);
  } on OfflineException {
    await store.enqueue('PAY', id, due);
    return 'Commande #$number : paiement à synchroniser';
  } on ApiException catch (e) {
    // La commande existe déjà : on ne la renvoie pas, elle s'encaisse depuis « Commandes ».
    return 'Commande #$number créée mais non payée : ${e.message}';
  }
  return 'Commande #$number payée : ${due['amount']} MAD';
}
