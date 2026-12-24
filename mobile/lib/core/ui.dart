import 'package:flutter/material.dart';

import 'theme.dart';

class Pill extends StatelessWidget {
  const Pill(this.text, {super.key, this.background = cafeTint, this.foreground = cafePrimary});
  const Pill.alert(this.text, {super.key}) : background = cafeRedTint, foreground = cafeRed;
  final String text;
  final Color background;
  final Color foreground;

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
        decoration: BoxDecoration(color: background, borderRadius: BorderRadius.circular(12)),
        child: Text(text, style: TextStyle(color: foreground, fontWeight: FontWeight.bold, fontSize: 12)),
      );
}

/// Carte blanche avec un titre, comme les « card » du desktop.
class SectionCard extends StatelessWidget {
  const SectionCard(this.title, {super.key, required this.children});
  final String title;
  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Card(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, spacing: 8, children: [
            Text(title,
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold, color: cafeDark)),
            ...children,
          ]),
        ),
      );
}

/// Message affiché à la place d'une liste vide.
class Empty extends StatelessWidget {
  const Empty(this.title, this.hint, {super.key});
  final String title;
  final String hint;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.all(40),
        child: Column(spacing: 6, children: [
          Text(title, textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleMedium),
          Text(hint, textAlign: TextAlign.center, style: const TextStyle(color: cafeMuted)),
        ]),
      );
}

/// Boîte de dialogue avec le logo et les couleurs de l'application.
class CafeDialog extends StatelessWidget {
  const CafeDialog({super.key, required this.title, this.hint, this.content, required this.actions});
  final String title;
  final String? hint;
  final Widget? content;
  final List<Widget> actions;

  @override
  Widget build(BuildContext context) => AlertDialog(
        scrollable: true,
        title: Row(spacing: 14, children: [
          Image.asset('assets/logo.png', width: 44, height: 44),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(title,
                  style: const TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: cafePrimary)),
              if (hint != null)
                Text(hint!, style: const TextStyle(fontSize: 12, color: cafeMuted)),
            ]),
          ),
        ]),
        content: content,
        actions: actions,
      );
}

Future<bool> confirm(BuildContext context, String question) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => CafeDialog(title: 'Confirmation', content: Text(question), actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Annuler')),
        FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Confirmer')),
      ]),
    ) ??
    false;

/// Saisie d'une valeur ; null si la boîte est fermée.
Future<String?> prompt(BuildContext context, String title,
        {String? hint, String initial = '', TextInputType? keyboard, int maxLines = 1}) =>
    showDialog<String>(
      context: context,
      builder: (_) => _Prompt(title, hint, initial, keyboard, maxLines),
    );

class _Prompt extends StatefulWidget {
  const _Prompt(this.title, this.hint, this.initial, this.keyboard, this.maxLines);
  final String title;
  final String? hint;
  final String initial;
  final TextInputType? keyboard;
  final int maxLines;

  @override
  State<_Prompt> createState() => _PromptState();
}

class _PromptState extends State<_Prompt> {
  late final _value = TextEditingController(text: widget.initial);

  @override
  void dispose() {
    _value.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => CafeDialog(
        title: widget.title,
        hint: widget.hint,
        content: TextField(
            controller: _value,
            autofocus: true,
            keyboardType: widget.keyboard,
            minLines: 1,
            maxLines: widget.maxLines),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
          FilledButton(
              onPressed: () => Navigator.pop(context, _value.text.trim()), child: const Text('OK')),
        ],
      );
}

/// Choix dans une liste ; null si la feuille est fermée.
Future<T?> choose<T>(BuildContext context, String title, Map<String, T> choices) => showModalBottomSheet<T>(
      context: context,
      showDragHandle: true,
      builder: (context) => SafeArea(
        child: ListView(shrinkWrap: true, children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Text(title, style: Theme.of(context).textTheme.titleMedium),
          ),
          if (choices.isEmpty) const Empty('Aucun choix disponible', ''),
          for (final entry in choices.entries)
            ListTile(title: Text(entry.key), onTap: () => Navigator.pop(context, entry.value)),
        ]),
      ),
    );

void toast(BuildContext context, String message) =>
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
