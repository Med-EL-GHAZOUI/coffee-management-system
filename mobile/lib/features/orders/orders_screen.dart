import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';
import 'new_order_screen.dart';

const _next = {'PENDING': 'PREPARING', 'PREPARING': 'READY', 'READY': 'SERVED'};
const _labels = {
  'PENDING': 'En attente',
  'PREPARING': 'En préparation',
  'READY': 'Prête',
  'SERVED': 'Servie',
};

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
              const Padding(padding: EdgeInsets.all(32), child: Center(child: Text('Aucune commande en cours'))),
            for (final order in orders)
              Card(
                child: ListTile(
                  title: Text('#${order['orderNumber']} · ${_labels[order['status']] ?? order['status']}'),
                  subtitle: Text([
                    for (final i in order['items']) '${i['quantity']} × ${i['productName']}',
                    money(order['total']),
                  ].join('\n')),
                  trailing: api.can('ORDER_PREPARE') && _next.containsKey(order['status'])
                      ? IconButton.filled(
                          tooltip: _labels[_next[order['status']]],
                          icon: const Icon(Icons.arrow_forward),
                          onPressed: () => attempt(context, () async {
                                await api.post('/api/orders/${order['id']}/status',
                                    {'status': _next[order['status']]});
                                ref.read(revisionProvider.notifier).bump();
                              }))
                      : null,
                ),
              ),
            const SizedBox(height: 80),
          ]),
    );
  }
}
