import 'dart:io';
import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path/path.dart' show join;
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';
import '../dashboard/dashboard_screen.dart';

class ReportsScreen extends ConsumerStatefulWidget {
  const ReportsScreen({super.key});

  @override
  ConsumerState<ReportsScreen> createState() => _ReportsScreenState();
}

class _ReportsScreenState extends ConsumerState<ReportsScreen> {
  late DateTime _to = DateUtils.dateOnly(DateTime.now());
  late DateTime _from = DateTime(_to.year, _to.month);
  bool _busy = false;

  static String _iso(DateTime date) => date.toIso8601String().substring(0, 10);
  String get _range => 'from=${_iso(_from)}&to=${_iso(_to)}';

  void _period(DateTime from) => setState(() {
        _from = from;
        _to = DateUtils.dateOnly(DateTime.now());
      });

  Future<void> _pickRange() async {
    final range = await showDateRangePicker(
        context: context,
        firstDate: DateTime(2020),
        lastDate: DateTime.now(),
        initialDateRange: DateTimeRange(start: _from, end: _to));
    if (range != null) {
      setState(() {
        _from = range.start;
        _to = range.end;
      });
    }
  }

  /// Télécharge le rapport puis propose de l'ouvrir ou de l'envoyer.
  Future<void> _export(String format) async {
    setState(() => _busy = true);
    await attempt(context, () async {
      final bytes = await ref.read(apiProvider).bytes('/api/reports/export.$format?$_range');
      final file = File(join((await getTemporaryDirectory()).path,
          'rapport-${_iso(_from)}-${_iso(_to)}.$format'));
      await file.writeAsBytes(Uint8List.fromList(bytes));
      await SharePlus.instance.share(ShareParams(files: [XFile(file.path)]));
    });
    if (mounted) setState(() => _busy = false);
  }

  @override
  Widget build(BuildContext context) {
    final today = DateUtils.dateOnly(DateTime.now());
    return Column(children: [
      Padding(
        padding: const EdgeInsets.symmetric(horizontal: 12),
        child: Wrap(spacing: 8, children: [
          OutlinedButton.icon(
              onPressed: _pickRange,
              icon: const Icon(Icons.date_range),
              label: Text('${_iso(_from)} → ${_iso(_to)}')),
          ActionChip(label: const Text("Aujourd'hui"), onPressed: () => _period(today)),
          ActionChip(
              label: const Text('7 jours'),
              onPressed: () => _period(today.subtract(const Duration(days: 6)))),
          ActionChip(
              label: const Text('Ce mois'),
              onPressed: () => _period(DateTime(today.year, today.month))),
        ]),
      ),
      Expanded(
        child: Remote('/api/reports/summary?$_range', builder: (s) => [
              StatCard('Chiffre d\'affaires', money(s['revenue'])),
              StatCard('Commandes payées', '${s['orders']}'),
              StatCard('Panier moyen', money(s['averageBasket'])),
              StatCard('Dépenses', money(s['expenses'])),
              StatCard('Coût des produits vendus', money(s['costOfGoods'])),
              StatCard('Bénéfice estimé', money(s['estimatedProfit']),
                  alert: s['estimatedProfit'] < 0, highlight: s['estimatedProfit'] >= 0),
              FilledButton(
                  onPressed: _busy ? null : () => _export('pdf'), child: const Text('Export PDF')),
              OutlinedButton(
                  onPressed: _busy ? null : () => _export('xlsx'), child: const Text('Export Excel')),
            ]),
      ),
    ]);
  }
}
