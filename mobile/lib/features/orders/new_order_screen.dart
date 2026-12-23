import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';
import 'product_photo.dart';
import 'line_options.dart';
import 'order_draft.dart';

class NewOrderScreen extends ConsumerStatefulWidget {
  const NewOrderScreen({super.key});

  @override
  ConsumerState<NewOrderScreen> createState() => _NewOrderScreenState();
}

class _NewOrderScreenState extends ConsumerState<NewOrderScreen> {
  final List<OrderLine> _lines = [];
  String? _tableId;
  bool _busy = false;

  Future<void> _submit() async {
    setState(() => _busy = true);
    final navigator = Navigator.of(context);
    final messenger = ScaffoldMessenger.of(context);
    await attempt(context, () async {
      final message = await submitOrder(ref.read(apiProvider), ref.read(storeProvider), _lines,
          tableId: _tableId);
      messenger.showSnackBar(SnackBar(content: Text(message)));
      navigator.pop();
    });
    if (mounted) setState(() => _busy = false);
  }

  OrderLine? _plain(String productId) =>
      _lines.where((l) => l.productId == productId && l.isPlain).firstOrNull;

  void _change(OrderLine line, int delta) => setState(() {
        line.quantity += delta;
        if (line.quantity <= 0) _lines.remove(line);
      });

  void _add(String productId) {
    final line = _plain(productId);
    line == null ? setState(() => _lines.add(OrderLine(productId))) : _change(line, 1);
  }

  Future<void> _customize(dynamic product, List<dynamic> supplements) async {
    final line = await askLineOptions(context, product, supplements);
    if (line != null && mounted) setState(() => _lines.add(line));
  }

  /// Lignes avec suppléments ou note, affichées sous leur produit.
  Widget _customLine(OrderLine line, List<dynamic> supplements) {
    final names = [
      for (final s in supplements)
        if (line.supplementIds.contains(s['id'])) s['name'] as String,
      if (line.note.isNotEmpty) line.note,
    ];
    return ListTile(
      dense: true,
      title: Text(names.join(', ')),
      trailing: Row(mainAxisSize: MainAxisSize.min, children: [
        IconButton(onPressed: () => _change(line, -1), icon: const Icon(Icons.remove)),
        Text('${line.quantity}'),
        IconButton(onPressed: () => _change(line, 1), icon: const Icon(Icons.add)),
      ]),
    );
  }

  @override
  Widget build(BuildContext context) {
    final tables = ref.watch(fetchProvider('/api/tables')).value?.data as List? ?? const [];
    final supplements = [
      for (final s in ref.watch(fetchProvider('/api/supplements')).valueOrNull?.data as List? ?? const [])
        if (s['active'] == true) s
    ];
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
                      child: Column(children: [
                        ListTile(
                          leading: ProductPhoto(p['imageUrl'] as String?),
                          title: Text(p['name']),
                          subtitle: Text(money(p['currentPrice'])),
                          trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                            IconButton(
                                tooltip: 'Suppléments et note',
                                onPressed: () => _customize(p, supplements),
                                icon: const Icon(Icons.tune)),
                            if (_plain(p['id']) case final line?) ...[
                              IconButton(
                                  onPressed: () => _change(line, -1), icon: const Icon(Icons.remove)),
                              Text('${line.quantity}'),
                            ],
                            IconButton.filled(
                                onPressed: () => _add(p['id']), icon: const Icon(Icons.add)),
                          ]),
                        ),
                        for (final line in _lines)
                          if (line.productId == p['id'] && !line.isPlain)
                            _customLine(line, supplements),
                      ]),
                    ),
              ]),
        ),
        SafeArea(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: FilledButton(
                onPressed: _lines.isEmpty || _busy ? null : _submit,
                child: Text('Envoyer (${_lines.fold(0, (sum, l) => sum + l.quantity)})')),
          ),
        ),
      ]),
    );
  }
}
