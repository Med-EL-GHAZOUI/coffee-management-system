import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../providers/providers.dart';

/// Chargement, erreur, hors ligne et « tirer pour actualiser » communs à tous les écrans.
class Remote extends ConsumerWidget {
  const Remote(this.path, {super.key, required this.builder});
  final String path;
  final List<Widget> Function(dynamic data) builder;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final result = ref.watch(fetchProvider(path));
    return RefreshIndicator(
      onRefresh: () => ref.refresh(fetchProvider(path).future),
      child: result.when(
        skipLoadingOnReload: true,
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => ListView(children: [
          Padding(padding: const EdgeInsets.all(32), child: Text('$e', textAlign: TextAlign.center))
        ]),
        // La marge basse laisse la place au bouton flottant.
        data: (loaded) => ListView(padding: const EdgeInsets.fromLTRB(12, 12, 12, 88), children: [
          if (loaded.offline)
            const Card(
                child: ListTile(
                    leading: Icon(Icons.cloud_off),
                    title: Text('Hors ligne : dernières données connues'))),
          ...builder(loaded.data),
        ]),
      ),
    );
  }
}

Future<void> attempt(BuildContext context, Future<void> Function() action) async {
  final messenger = ScaffoldMessenger.of(context);
  try {
    await action();
  } catch (e) {
    messenger.showSnackBar(SnackBar(content: Text('$e')));
  }
}
