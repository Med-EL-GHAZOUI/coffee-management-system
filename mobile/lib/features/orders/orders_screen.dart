import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:share_plus/share_plus.dart';
import 'package:uuid/uuid.dart';

import '../../core/async_list.dart';
import '../../core/labels.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';
import 'new_order_screen.dart';

const _next = {'PENDING': 'PREPARING', 'PREPARING': 'READY', 'READY': 'SERVED'};

class OrdersScreen extends ConsumerWidget {
  const OrdersScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final api = ref.watch(apiProvider);
    return Scaffold(
      floatingActionButton: api.can('ORDER_CREATE')
          ? FloatingActionButton.extended(
              icon: const Icon(Icons.add),
              label: const Text('Commande'),
              onPressed: () async {
                await Navigator.of(context)
                    .push(MaterialPageRoute<void>(builder: (_) => const NewOrderScreen()));
                ref.read(revisionProvider.notifier).bump();
              })
          : null,
      body: Remote('/api/orders/open', builder: (orders) => [
            if ((orders as List).isEmpty)
              const Empty('Aucune commande en cours',
                  'Les commandes envoyées depuis le point de vente apparaîtront ici.'),
            for (final order in orders) _OrderCard(order, orders),
          ]),
    );
  }
}

class _OrderCard extends ConsumerWidget {
  const _OrderCard(this.order, this.all);
  final dynamic order;
  final List<dynamic> all;

  String get _path => '/api/orders/${order['id']}';

  Future<void> _post(BuildContext context, WidgetRef ref, String action, Object body) =>
      attempt(context, () async {
        await ref.read(apiProvider).post('$_path/$action', body);
        ref.read(revisionProvider.notifier).bump();
      });

  Future<void> _pay(BuildContext context, WidgetRef ref) async {
    final value = await prompt(context, 'Encaisser',
        hint: 'Montant en espèces en MAD, paiement partiel possible',
        initial: '${order['remaining']}',
        keyboard: const TextInputType.numberWithOptions(decimal: true));
    if (value == null || !context.mounted) return;
    await _post(context, ref, 'payments', {
      'amount': value.replaceAll(',', '.'),
      'method': 'CASH',
      'idempotencyKey': const Uuid().v4(),
    });
  }

  Future<void> _receipt(BuildContext context, WidgetRef ref) => attempt(context, () async {
        final text = await ref.read(apiProvider).text('$_path/receipt');
        if (!context.mounted) return;
        await showDialog<void>(
          context: context,
          builder: (context) => CafeDialog(
            title: 'Ticket',
            hint: 'Commande #${order['orderNumber']}',
            content: FittedBox(
                child: Text(text, style: const TextStyle(fontFamily: 'monospace', fontSize: 13))),
            actions: [
              TextButton(onPressed: () => Navigator.pop(context), child: const Text('Fermer')),
              FilledButton(
                  onPressed: () => SharePlus.instance.share(ShareParams(text: text)),
                  child: const Text('Partager')),
            ],
          ),
        );
      });

  Future<void> _transfer(BuildContext context, WidgetRef ref) => attempt(context, () async {
        final tables = await ref.read(apiProvider).get('/api/tables') as List;
        if (!context.mounted) return;
        final table = await choose<String>(context, 'Table de destination',
            {for (final t in tables) 'Table ${t['tableNumber']}': '${t['id']}'},
            icon: (_) => Icons.table_restaurant_outlined);
        if (table != null && context.mounted) {
          await _post(context, ref, 'transfer', {'tableId': table});
        }
      });

  Future<void> _merge(BuildContext context, WidgetRef ref) async {
    final other = await choose<String>(context, 'Commande à absorber', {
      for (final o in all)
        if (o['id'] != order['id']) '#${o['orderNumber']}': '${o['id']}'
    }, icon: (_) => Icons.receipt_long_outlined);
    if (other != null && context.mounted) {
      await _post(context, ref, 'merge', {'sourceOrderId': other});
    }
  }

  Future<void> _cancel(BuildContext context, WidgetRef ref) async {
    final reason = await prompt(context, 'Annuler la commande', hint: "Indiquez le motif d'annulation");
    if (reason != null && reason.isNotEmpty && context.mounted) {
      await _post(context, ref, 'cancel', {'reason': reason});
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final api = ref.watch(apiProvider);
    final next = _next[order['status']];
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, spacing: 6, children: [
          Row(children: [
            Expanded(
                child: Text('#${order['orderNumber']}',
                    style: const TextStyle(
                        fontSize: 22, fontWeight: FontWeight.bold, color: cafePrimary))),
            Pill(label(order['status'])),
          ]),
          for (final item in order['items']) ...[
            Text('${item['quantity']} × ${item['productName']}'),
            if ('${item['note'] ?? ''}'.isNotEmpty)
              Text(item['note'], style: const TextStyle(color: cafeMuted, fontSize: 12)),
          ],
          Text('Total ${money(order['total'])} · Reste ${money(order['remaining'])}'),
          Wrap(spacing: 6, children: [
            if (next != null && api.can('ORDER_PREPARE'))
              FilledButton(
                  onPressed: () => _post(context, ref, 'status', {'status': next}),
                  child: Text('→ ${label(next)}')),
            if (order['paymentStatus'] != 'PAID' && api.can('PAYMENT_PROCESS'))
              OutlinedButton(onPressed: () => _pay(context, ref), child: const Text('Encaisser')),
            OutlinedButton(onPressed: () => _receipt(context, ref), child: const Text('Ticket')),
            OutlinedButton(
                onPressed: () => _transfer(context, ref), child: const Text('Changer de table')),
            OutlinedButton(onPressed: () => _merge(context, ref), child: const Text('Fusionner')),
            if (api.can('ORDER_CANCEL'))
              OutlinedButton(
                  style: OutlinedButton.styleFrom(
                      foregroundColor: cafeRed, side: const BorderSide(color: cafeRed)),
                  onPressed: () => _cancel(context, ref),
                  child: const Text('Annuler')),
          ]),
        ]),
      ),
    );
  }
}
