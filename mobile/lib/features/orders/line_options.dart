import 'package:flutter/material.dart';

import '../../core/theme.dart';
import 'order_draft.dart';

/// Choix des suppléments et de la note ; retourne null si la feuille est fermée.
Future<OrderLine?> askLineOptions(BuildContext context, dynamic product, List<dynamic> supplements) =>
    showModalBottomSheet<OrderLine>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _LineOptions(product, supplements),
    );

class _LineOptions extends StatefulWidget {
  const _LineOptions(this.product, this.supplements);
  final dynamic product;
  final List<dynamic> supplements;

  @override
  State<_LineOptions> createState() => _LineOptionsState();
}

class _LineOptionsState extends State<_LineOptions> {
  final Set<String> _chosen = {};
  final _note = TextEditingController();

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Padding(
        // La feuille reste au-dessus du clavier.
        padding: EdgeInsets.fromLTRB(16, 16, 16, 16 + MediaQuery.viewInsetsOf(context).bottom),
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Text(widget.product['name'], style: Theme.of(context).textTheme.titleMedium),
            for (final s in widget.supplements)
              CheckboxListTile(
                title: Text(s['name']),
                subtitle: Text('+ ${money(s['price'])}'),
                value: _chosen.contains(s['id']),
                onChanged: (on) =>
                    setState(() => on! ? _chosen.add(s['id']) : _chosen.remove(s['id'])),
              ),
            TextField(
              controller: _note,
              maxLength: 200,
              decoration: const InputDecoration(labelText: 'Note (sans sucre…)'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(
                  context,
                  OrderLine(widget.product['id'],
                      supplementIds: _chosen.toList(), note: _note.text.trim())),
              child: const Text('Ajouter'),
            ),
          ]),
        ),
      );
}
