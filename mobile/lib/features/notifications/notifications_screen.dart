import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../providers/providers.dart';

class NotificationsScreen extends ConsumerWidget {
  const NotificationsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) => Remote('/api/notifications', builder: (items) => [
        for (final n in items)
          Card(
            child: ListTile(
              leading: Icon(n['read'] == true ? Icons.notifications_none : Icons.notifications_active),
              title: Text(n['message']),
              onTap: n['read'] == true
                  ? null
                  : () => attempt(context, () async {
                        await ref.read(apiProvider).post('/api/notifications/${n['id']}/read');
                        ref.read(revisionProvider.notifier).bump();
                      }),
            ),
          ),
      ]);
}
