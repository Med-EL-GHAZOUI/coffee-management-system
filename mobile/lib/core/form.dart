import 'package:flutter/material.dart';

import 'async_list.dart';

enum Kind { text, optional, number, date, check, choice, password }

/// Un champ de formulaire ; [choices] : libellé → valeur envoyée.
class Field {
  const Field(this.name, this.label, [this.kind = Kind.text, this.choices, this.initial]);
  final String name;
  final String label;
  final Kind kind;
  final Future<Map<String, String>> Function()? choices;

  /// Valeur de départ, à la place de la propriété [name] de l'élément modifié.
  final String Function(dynamic row)? initial;

  String start(dynamic row) => initial?.call(row) ?? '${row?[name] ?? ''}';
}

/// Ouvre le formulaire puis envoie les valeurs ; les listes de choix sont chargées avant.
/// Le formulaire reste ouvert tant que le serveur refuse l'envoi. Retourne true après un envoi réussi.
Future<bool> openForm(BuildContext context, String title, List<Field> fields,
    Future<void> Function(Map<String, dynamic> values) submit,
    {dynamic row}) async {
  final options = <String, Map<String, String>>{};
  var loaded = false;
  await attempt(context, () async {
    for (final field in fields) {
      if (field.kind == Kind.choice) options[field.name] = await field.choices!();
    }
    loaded = true;
  });
  if (!loaded || !context.mounted) return false;
  return await Navigator.of(context).push<bool>(MaterialPageRoute(
          fullscreenDialog: true,
          builder: (_) => _FormPage(title, fields, options, row, submit))) ??
      false;
}

class _FormPage extends StatefulWidget {
  const _FormPage(this.title, this.fields, this.options, this.row, this.submit);
  final String title;
  final List<Field> fields;
  final Map<String, Map<String, String>> options;
  final dynamic row;
  final Future<void> Function(Map<String, dynamic>) submit;

  @override
  State<_FormPage> createState() => _FormPageState();
}

class _FormPageState extends State<_FormPage> {
  final _texts = <String, TextEditingController>{};
  final _checks = <String, bool>{};
  final _choices = <String, String?>{};
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    for (final field in widget.fields) {
      final start = field.start(widget.row);
      switch (field.kind) {
        case Kind.check:
          _checks[field.name] = start.isEmpty || start == 'true';
        case Kind.choice:
          _choices[field.name] = widget.options[field.name]!.containsValue(start) ? start : null;
        default:
          _texts[field.name] = TextEditingController(text: start);
      }
    }
  }

  @override
  void dispose() {
    for (final controller in _texts.values) {
      controller.dispose();
    }
    super.dispose();
  }

  Object? _value(Field field) {
    if (field.kind == Kind.check) return _checks[field.name];
    if (field.kind == Kind.choice) return _choices[field.name];
    var text = _texts[field.name]!.text;
    if (field.kind == Kind.password) return text.isEmpty ? null : text;
    text = text.trim();
    if (field.kind == Kind.number) text = text.replaceAll(',', '.');
    return text.isEmpty && field.kind != Kind.text ? null : text;
  }

  Future<void> _save() async {
    setState(() => _busy = true);
    final navigator = Navigator.of(context);
    await attempt(context, () async {
      await widget.submit({for (final field in widget.fields) field.name: _value(field)});
      navigator.pop(true);
    });
    if (mounted) setState(() => _busy = false);
  }

  Future<void> _pickDate(TextEditingController controller) async {
    final picked = await showDatePicker(
        context: context,
        initialDate: DateTime.tryParse(controller.text) ?? DateTime.now(),
        firstDate: DateTime(2020),
        lastDate: DateTime(2100));
    if (picked != null) controller.text = picked.toIso8601String().substring(0, 10);
  }

  Widget _input(Field field) => switch (field.kind) {
        Kind.check => SwitchListTile(
            title: Text(field.label),
            value: _checks[field.name]!,
            onChanged: (on) => setState(() => _checks[field.name] = on)),
        Kind.choice => DropdownButtonFormField<String>(
            initialValue: _choices[field.name],
            isExpanded: true,
            decoration: InputDecoration(labelText: field.label),
            items: [
              for (final entry in widget.options[field.name]!.entries)
                DropdownMenuItem(value: entry.value, child: Text(entry.key)),
            ],
            onChanged: (value) => _choices[field.name] = value),
        Kind.date => TextField(
            controller: _texts[field.name],
            readOnly: true,
            onTap: () => _pickDate(_texts[field.name]!),
            decoration: InputDecoration(
                labelText: field.label,
                suffixIcon: IconButton(
                    icon: const Icon(Icons.clear), onPressed: _texts[field.name]!.clear))),
        _ => TextField(
            controller: _texts[field.name],
            obscureText: field.kind == Kind.password,
            keyboardType: field.kind == Kind.number
                ? const TextInputType.numberWithOptions(decimal: true)
                : null,
            decoration: InputDecoration(labelText: field.label)),
      };

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: Text(widget.title)),
        body: ListView(padding: const EdgeInsets.all(16), children: [
          for (final field in widget.fields)
            Padding(padding: const EdgeInsets.only(bottom: 12), child: _input(field)),
          FilledButton(onPressed: _busy ? null : _save, child: const Text('Enregistrer')),
        ]),
      );
}
