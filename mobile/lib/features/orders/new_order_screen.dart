import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';
import 'product_photo.dart';
import 'order_draft.dart';

class NewOrderScreen extends ConsumerStatefulWidget {
  const NewOrderScreen({super.key});

  @override
  ConsumerState<NewOrderScreen> createState() => _NewOrderScreenState();
}

class _NewOrderScreenState extends ConsumerState<NewOrderScreen> {
  final Map<String, int> _quantities = {};
  String? _tableId;
  bool _busy = false;

  Future<void> _submit() async {
    setState(() => _busy = true);
    final navigator = Navigator.of(context);
    final messenger = ScaffoldMessenger.of(context);
    await attempt(context, () async {
      final message = await submitOrder(ref.read(apiProvider), ref.read(storeProvider), _quantities,
          tableId: _tableId);
      messenger.showSnackBar(SnackBar(content: Text(message)));
      navigator.pop();
    });
    if (mounted) setState(() => _busy = false);
  }

  void _change(String id, int delta) => setState(() {
        final next = (_quantities[id] ?? 0) + delta;
        next <= 0 ? _quantities.remove(id) : _quantities[id] = next;
      });

  @override
  Widget build(BuildContext context) {
    final tables = ref.watch(fetchProvider('/api/tables')).value?.data as List? ?? const [];
    return Scaffold(
      appBar: AppBar(title: const Text('Nouvelle commande')),
      body: Column(children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16),
          child: DropdownButton<String?>(
            isExpanded: true,
            value: _tableId,
            items: [
              const DropdownMenuItem(value: null, child: Text('À emporter')),
              for (final t in tables)
                DropdownMenuItem(value: t['id'] as String, child: Text('Table ${t['tableNumber']}')),
            ],
            onChanged: (value) => setState(() => _tableId = value),
          ),
        ),
        Expanded(
          child: Remote('/api/products', builder: (products) => [
                for (final p in products)
                  if (p['available'] == true)
                    Card(
                      child: ListTile(
                        leading: ProductPhoto(p['imageUrl'] as String?),
                        title: Text(p['name']),
                        subtitle: Text(money(p['currentPrice'])),
                        trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                          if (_quantities.containsKey(p['id'])) ...[
                            IconButton(
                                onPressed: () => _change(p['id'], -1), icon: const Icon(Icons.remove)),
                            Text('${_quantities[p['id']]}'),
                          ],
                          IconButton.filled(
                              onPressed: () => _change(p['id'], 1), icon: const Icon(Icons.add)),
                        ]),
                      ),
                    ),
              ]),
        ),
        SafeArea(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: FilledButton(
                onPressed: _quantities.isEmpty || _busy ? null : _submit,
                child: Text('Envoyer (${_quantities.values.fold(0, (a, b) => a + b)})')),
          ),
        ),
      ]),
    );
  }
}
