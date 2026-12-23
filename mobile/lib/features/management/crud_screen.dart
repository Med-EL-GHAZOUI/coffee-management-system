import 'package:flutter/material.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';

/// Action proposée sur un élément de la liste.
class RowAction {
  const RowAction(this.label, this.icon, this.run, {this.danger = false});
  final String label;
  final IconData icon;
  final Future<void> Function(BuildContext context, dynamic row) run;
  final bool danger;
}

/// Écran liste + recherche + actions, réutilisé par les modules de gestion.
class CrudScreen extends StatefulWidget {
  const CrudScreen(this.path,
      {super.key,
      required this.title,
      required this.subtitle,
      this.trailing,
      this.leading,
      this.addLabel = 'Ajouter',
      this.add,
      this.actions = const []});

  final String path;
  final String Function(dynamic row) title;
  final String Function(dynamic row) subtitle;
  final Widget Function(dynamic row)? trailing;
  final Widget Function(dynamic row)? leading;
  final String addLabel;
  final Future<void> Function(BuildContext context)? add;
  final List<RowAction> actions;

  @override
  State<CrudScreen> createState() => _CrudScreenState();
}

class _CrudScreenState extends State<CrudScreen> {
  String _query = '';

  bool _matches(dynamic row) =>
      '${widget.title(row)} ${widget.subtitle(row)}'.toLowerCase().contains(_query);

  Future<void> _open(dynamic row) async {
    final action = await choose(context, widget.title(row), {
      for (final action in widget.actions) action.label: action,
    });
    if (action != null && mounted) await action.run(context, row);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
        floatingActionButton: widget.add == null
            ? null
            : FloatingActionButton.extended(
                icon: const Icon(Icons.add),
                label: Text(widget.addLabel),
                onPressed: () => widget.add!(context)),
        body: Column(children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 12),
            child: TextField(
              decoration: const InputDecoration(
                  hintText: 'Rechercher…', prefixIcon: Icon(Icons.search), isDense: true),
              onChanged: (text) => setState(() => _query = text.toLowerCase().trim()),
            ),
          ),
          Expanded(
            child: Remote(widget.path, builder: (data) {
              final rows = [
                for (final row in data as List)
                  if (_matches(row)) row
              ];
              return [
                if (rows.isEmpty)
                  const Empty('Rien à afficher', 'Les éléments ajoutés apparaîtront ici.'),
                for (final row in rows)
                  Card(
                    child: ListTile(
                      leading: widget.leading?.call(row),
                      title: Text(widget.title(row)),
                      subtitle: Text(widget.subtitle(row), style: const TextStyle(color: cafeMuted)),
                      trailing: widget.trailing?.call(row),
                      onTap: widget.actions.isEmpty ? null : () => _open(row),
                    ),
                  ),
              ];
            }),
          ),
        ]),
      );
}
