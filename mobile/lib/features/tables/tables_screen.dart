import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/labels.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';

/// Plan des tables.
class TablesScreen extends ConsumerWidget {
  const TablesScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) => Remote('/api/tables', builder: (data) {
        final tables = data as List;
        final occupied = tables.where((t) => t['status'] == 'OCCUPIED').length;
        final reserved = tables.where((t) => t['status'] == 'RESERVED').length;
        if (tables.isEmpty) {
          return const [
            Empty('Aucune table',
                'Ajoutez vos tables dans Catalogue › Config. tables pour pouvoir prendre des commandes.')
          ];
        }
        return [
          Padding(
            padding: const EdgeInsets.all(8),
            child: Text(
                '${tables.length - occupied - reserved} disponible(s) · $occupied occupée(s) · '
                '$reserved réservée(s)',
                style: const TextStyle(color: cafeMuted)),
          ),
          GridView(
              // Hauteur fixe : le bouton reste entier même sur une carte étroite.
              gridDelegate: SliverGridDelegateWithMaxCrossAxisExtent(
                  maxCrossAxisExtent: 180,
                  mainAxisExtent: 90 + MediaQuery.textScalerOf(context).scale(90)),
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              children: [for (final t in tables) _card(context, ref, t)]),
        ];
      });

  Widget _card(BuildContext context, WidgetRef ref, dynamic table) {
    final status = table['status'];
    final awaitingClear = table['awaitingClear'] == true;
    final api = ref.read(apiProvider);
    return Card(
      child: Column(mainAxisAlignment: MainAxisAlignment.center, spacing: 6, children: [
        Text('${table['tableNumber']}',
            style: const TextStyle(fontSize: 26, fontWeight: FontWeight.bold)),
        Text('${table['capacity']} places', style: const TextStyle(color: cafeMuted)),
        switch (status) {
          'OCCUPIED' => awaitingClear ? const Pill('Payée · à libérer') : Pill.alert(label(status)),
          'RESERVED' => Pill(label(status),
              background: const Color(0xFFFDF1DE), foreground: const Color(0xFF8A5300)),
          _ => const Pill('Disponible'),
        },
        if (status != 'OCCUPIED' && api.can('ORDER_CREATE'))
          OutlinedButton(
              onPressed: () => attempt(context, () async {
                    final action = status == 'RESERVED' ? 'release' : 'reserve';
                    await api.post('/api/tables/${table['id']}/$action');
                    ref.read(revisionProvider.notifier).bump();
                  }),
              child: Text(status == 'RESERVED' ? 'Libérer' : 'Réserver')),
        if (awaitingClear && api.can('ORDER_CREATE'))
          FilledButton(
              onPressed: () => attempt(context, () async {
                    await api.post('/api/tables/${table['id']}/clear');
                    ref.read(revisionProvider.notifier).bump();
                  }),
              child: const Text('Table vide')),
      ]),
    );
  }
}
