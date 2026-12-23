import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';

class DashboardScreen extends ConsumerWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (!ref.watch(apiProvider).can('REPORT_VIEW')) {
      return Center(child: Text('Bonjour ${ref.watch(apiProvider).user?['fullName'] ?? ''}'));
    }
    return Remote('/api/reports/dashboard', builder: (d) {
      final today = d['today'];
      return [
        Card(
          color: cafeDark,
          child: ListTile(
            title: const Text("Chiffre d'affaires du jour", style: TextStyle(color: Colors.white70)),
            subtitle: Text(money(today['revenue']),
                style: const TextStyle(color: Colors.white, fontSize: 28, fontWeight: FontWeight.bold)),
          ),
        ),
        _stat('Commandes en cours', '${d['ordersInProgress']}'),
        _stat('Commandes payées', '${today['orders']}'),
        _stat('Panier moyen', money(today['averageBasket'])),
        _stat('Dépenses du jour', money(today['expenses'])),
        _stat('Tables occupées / libres', '${d['occupiedTables']} / ${d['availableTables']}'),
        _stat('Ingrédients en stock faible', '${d['lowStock']}'),
        const Padding(padding: EdgeInsets.all(8), child: Text('Meilleures ventes')),
        for (final p in d['topProducts']) _stat(p['name'], '${p['quantity']}'),
      ];
    });
  }

  Widget _stat(String label, String value) => Card(
      child: ListTile(title: Text(label), trailing: Text(value, style: const TextStyle(fontSize: 16))));
}
