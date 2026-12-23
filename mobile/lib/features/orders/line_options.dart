import 'package:flutter/material.dart';

import '../../core/theme.dart';
import 'order_draft.dart';

/// Choix des suppléments et de la note ; retourne null si la feuille est fermée.
Future<OrderLine?> askLineOptions(
        BuildContext context, String title, List<dynamic> supplements, OrderLine line) =>
    showModalBottomSheet<OrderLine>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (_) => _LineOptions(title, supplements, line),
    );

class _LineOptions extends StatefulWidget {
  const _LineOptions(this.title, this.supplements, this.line);
  final String title;
  final List<dynamic> supplements;
  final OrderLine line;

  @override
  State<_LineOptions> createState() => _LineOptionsState();
}

class _LineOptionsState extends State<_LineOptions> {
  late final Set<String> _chosen = {...widget.line.supplementIds};
  late final _note = TextEditingController(text: widget.line.note);

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Padding(
        // La feuille reste au-dessus du clavier.
        padding: EdgeInsets.fromLTRB(16, 0, 16, 16 + MediaQuery.viewInsetsOf(context).bottom),
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, spacing: 8, children: [
            Text(widget.title, style: Theme.of(context).textTheme.titleMedium),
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
                  OrderLine(widget.line.productId,
                      variantId: widget.line.variantId,
                      quantity: widget.line.quantity,
                      supplementIds: _chosen.toList(),
                      note: _note.text.trim())),
              child: const Text('Valider'),
            ),
          ]),
        ),
      );
}
