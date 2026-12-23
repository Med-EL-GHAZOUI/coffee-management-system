import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../providers/providers.dart';

class ProfileScreen extends ConsumerStatefulWidget {
  const ProfileScreen({super.key, required this.onLogout});
  final Future<void> Function() onLogout;

  @override
  ConsumerState<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends ConsumerState<ProfileScreen> {
  @override
  Widget build(BuildContext context) {
    final api = ref.watch(apiProvider);
    final store = ref.watch(storeProvider);
    ref.watch(revisionProvider);
    return ListView(padding: const EdgeInsets.all(12), children: [
      Card(
        child: ListTile(
          title: Text(api.user?['fullName'] ?? ''),
          subtitle: Text((api.user?['roles'] as List? ?? const []).join(', ')),
        ),
      ),
      FutureBuilder(
        future: store.pending(),
        builder: (context, snapshot) => Column(children: [
          for (final p in snapshot.data ?? const <Map<String, Object?>>[])
            Card(
              child: ListTile(
                title: Text('En attente : ${p['type']}'),
                subtitle: p['error'] == null ? null : Text('Refusée : ${p['error']}'),
                trailing: IconButton(
                  icon: const Icon(Icons.delete_outline),
                  tooltip: 'Abandonner',
                  onPressed: () async {
                    await store.remove(p['operation_id'] as String);
                    setState(() {});
                  },
                ),
              ),
            ),
        ]),
      ),
      OutlinedButton(onPressed: widget.onLogout, child: const Text('Se déconnecter')),
    ]);
  }
}
