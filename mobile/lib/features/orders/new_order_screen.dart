import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';
import 'line_options.dart';
import 'order_draft.dart';
import 'product_photo.dart';

/// Point de vente. Les montants affichés sont indicatifs : le serveur recalcule tous les prix.
class PosScreen extends ConsumerStatefulWidget {
  const PosScreen({super.key, this.onSent});

  /// Appelé après l'envoi d'une commande (pour fermer l'écran quand il a été ouvert par-dessus).
  final VoidCallback? onSent;

  @override
  ConsumerState<PosScreen> createState() => _PosScreenState();
}

class _PosScreenState extends ConsumerState<PosScreen> {
  final List<OrderLine> _lines = [];
  final _customer = TextEditingController();
  String? _tableId;
  String? _category;
  String _query = '';
  bool _busy = false;
  List<dynamic> _products = const [];
  List<dynamic> _supplements = const [];

  @override
  void dispose() {
    _customer.dispose();
    super.dispose();
  }

  List<dynamic> _list(String path) =>
      ref.watch(fetchProvider(path)).valueOrNull?.data as List? ?? const [];

  dynamic _product(String id) => _products.where((p) => p['id'] == id).firstOrNull;

  dynamic _variant(OrderLine line) => (_product(line.productId)?['variants'] as List? ?? const [])
      .where((v) => v['id'] == line.variantId)
      .firstOrNull;

  String _name(OrderLine line) {
    final variant = _variant(line);
    final name = '${_product(line.productId)?['name'] ?? 'Produit'}';
    return variant == null ? name : '$name (${variant['name']})';
  }

  num _amount(OrderLine line) {
    num price = _product(line.productId)?['currentPrice'] as num? ?? 0;
    price += _variant(line)?['priceDelta'] as num? ?? 0;
    for (final s in _supplements) {
      if (line.supplementIds.contains(s['id'])) price += s['price'] as num;
    }
    return price * line.quantity;
  }

  num get _total => _lines.fold<num>(0, (sum, line) => sum + _amount(line));
  int get _count => _lines.fold(0, (sum, line) => sum + line.quantity);

  Future<void> _add(dynamic product) async {
    final variants = [
      for (final v in product['variants'] as List? ?? const [])
        if (v['active'] != false) v
    ];
    String? variantId;
    if (variants.isNotEmpty) {
      variantId = await choose<String>(context, 'Taille de ${product['name']}',
          {for (final v in variants) '${v['name']}': '${v['id']}'},
          icon: (_) => Icons.local_cafe_outlined);
      if (variantId == null || !mounted) return;
    }
    setState(() {
      final same = _lines
          .where((l) => l.productId == product['id'] && l.variantId == variantId && l.isPlain)
          .firstOrNull;
      same == null
          ? _lines.add(OrderLine(product['id'], variantId: variantId))
          : same.quantity++;
    });
  }

  Future<bool> _submit({required bool pay}) async {
    setState(() => _busy = true);
    var sent = false;
    try {
      final message = await submitOrder(ref.read(apiProvider), ref.read(storeProvider), _lines,
          tableId: _tableId!, customerName: _customer.text.trim(), pay: pay, estimate: _total);
      sent = true;
      if (mounted) toast(context, message);
    } catch (e) {
      if (mounted) {
        await showDialog<void>(
            context: context,
            builder: (dialog) => CafeDialog(title: 'Une erreur est survenue', content: Text('$e'), actions: [
                  FilledButton(onPressed: () => Navigator.pop(dialog), child: const Text('OK')),
                ]));
      }
    }
    if (!mounted) return sent;
    setState(() {
      _busy = false;
      if (sent) {
        _lines.clear();
        _customer.clear();
        _tableId = null;
      }
    });
    if (sent) ref.read(revisionProvider.notifier).bump();
    return sent;
  }

  Future<void> _openCart(List<dynamic> tables) async {
    final sent = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (sheet) => StatefulBuilder(builder: (sheet, refresh) {
        void change(VoidCallback update) {
          setState(update);
          refresh(() {});
        }

        Future<void> send({required bool pay}) async {
          refresh(() {});
          final done = await _submit(pay: pay);
          if (!sheet.mounted) return;
          done ? Navigator.pop(sheet, true) : refresh(() {});
        }

        final empty = _lines.isEmpty;
        final blocked = empty || _busy || _tableId == null;
        return Padding(
          padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(sheet).bottom),
          child: SafeArea(
            child: ListView(shrinkWrap: true, padding: const EdgeInsets.all(16), children: [
              Text('Commande', style: Theme.of(sheet).textTheme.titleLarge),
              const SizedBox(height: 8),
              TextField(
                  controller: _customer,
                  decoration: const InputDecoration(labelText: 'Nom du client')),
              const SizedBox(height: 8),
              DropdownButtonFormField<String>(
                initialValue: tables.any((t) => t['id'] == _tableId) ? _tableId : null,
                isExpanded: true,
                decoration: InputDecoration(
                    labelText: tables.isEmpty ? 'Aucune table configurée' : 'Table'),
                items: [
                  for (final t in tables)
                    DropdownMenuItem(value: t['id'] as String, child: Text('Table ${t['tableNumber']}')),
                ],
                onChanged: (value) => change(() => _tableId = value),
              ),
              if (empty) const Empty('Panier vide', 'Touchez un produit pour l\'ajouter.'),
              for (final line in _lines.toList()) _cartLine(line, change),
              const Divider(),
              Row(children: [
                const Expanded(child: Text('Total', style: TextStyle(fontWeight: FontWeight.bold))),
                Text(money(_total),
                    style: const TextStyle(fontSize: 24, fontWeight: FontWeight.bold)),
              ]),
              const SizedBox(height: 12),
              if (_tableId == null)
                const Text('Choisissez une table pour envoyer la commande.',
                    style: TextStyle(color: cafeMuted, fontSize: 12)),
              if (ref.read(apiProvider).can('PAYMENT_PROCESS'))
                FilledButton(
                    onPressed: blocked ? null : () => send(pay: true),
                    child: const Text('Encaisser en espèces')),
              OutlinedButton(
                  onPressed: blocked ? null : () => send(pay: false),
                  child: const Text('Envoyer en préparation')),
            ]),
          ),
        );
      }),
    );
    if (sent == true) widget.onSent?.call();
  }

  Widget _cartLine(OrderLine line, void Function(VoidCallback) change) {
    final details = [
      for (final s in _supplements)
        if (line.supplementIds.contains(s['id'])) '${s['name']}',
      if (line.note.isNotEmpty) line.note,
    ].join(', ');
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.only(top: 12),
        child: Row(children: [
          Expanded(child: Text(_name(line))),
          Text(money(_amount(line))),
        ]),
      ),
      if (details.isNotEmpty) Text(details, style: const TextStyle(color: cafeMuted, fontSize: 12)),
      Row(children: [
        TextButton(
            onPressed: () async {
              final edited = await askLineOptions(context, _name(line), _supplements, line);
              final index = _lines.indexOf(line);
              if (edited != null && mounted && index >= 0) change(() => _lines[index] = edited);
            },
            child: const Text('Options')),
        const Spacer(),
        IconButton.outlined(
            onPressed: () => change(() {
                  if (--line.quantity <= 0) _lines.remove(line);
                }),
            icon: const Icon(Icons.remove)),
        Padding(padding: const EdgeInsets.symmetric(horizontal: 12), child: Text('${line.quantity}')),
        IconButton.outlined(
            onPressed: () => change(() => line.quantity++), icon: const Icon(Icons.add)),
      ]),
    ]);
  }

  Widget _tile(dynamic product) {
    final quantity = _lines
        .where((l) => l.productId == product['id'])
        .fold(0, (sum, l) => sum + l.quantity);
    return Card(
      margin: EdgeInsets.zero,
      clipBehavior: Clip.antiAlias,
      shape: RoundedRectangleBorder(
          side: BorderSide(color: quantity > 0 ? cafePrimary : cafeLine, width: quantity > 0 ? 2 : 1),
          borderRadius: BorderRadius.circular(16)),
      child: InkWell(
        onTap: () => _add(product),
        child: Padding(
          padding: const EdgeInsets.all(8),
          child: Column(mainAxisAlignment: MainAxisAlignment.center, spacing: 4, children: [
            Badge.count(
                count: quantity,
                isLabelVisible: quantity > 0,
                backgroundColor: cafePrimary,
                child: ProductPhoto(product['imageUrl'] as String?, size: 72)),
            Text(product['name'], maxLines: 2, overflow: TextOverflow.ellipsis, textAlign: TextAlign.center),
            Text(money(product['currentPrice']),
                style: const TextStyle(color: cafePrimary, fontWeight: FontWeight.bold)),
          ]),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    _products = _list('/api/products');
    _supplements = [
      for (final s in _list('/api/supplements'))
        if (s['active'] == true) s
    ];
    final categories = [
      for (final c in _list('/api/categories'))
        if (c['active'] == true) c
    ];
    final tables = _list('/api/tables');
    final result = ref.watch(fetchProvider('/api/products'));
    final visible = [
      for (final p in _products)
        if (p['available'] == true &&
            (_category == null || p['categoryId'] == _category) &&
            '${p['name']}'.toLowerCase().contains(_query))
          p
    ];
    return Column(children: [
      Padding(
        padding: const EdgeInsets.symmetric(horizontal: 12),
        child: TextField(
          decoration: const InputDecoration(
              hintText: 'Rechercher un produit', prefixIcon: Icon(Icons.search), isDense: true),
          onChanged: (text) => setState(() => _query = text.toLowerCase().trim()),
        ),
      ),
      SizedBox(
        height: 56,
        child: ListView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            children: [
              for (final c in [null, ...categories])
                Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: ChoiceChip(
                      label: Text(c == null ? 'Tout' : c['name']),
                      selected: _category == c?['id'],
                      onSelected: (_) => setState(() => _category = c?['id'] as String?)),
                ),
            ]),
      ),
      Expanded(
        child: result.isLoading && _products.isEmpty
            ? const Center(child: CircularProgressIndicator())
            : result.hasError && _products.isEmpty
                ? Center(child: Text('${result.error}'))
                : visible.isEmpty
                    ? const Empty('Aucun produit trouvé', 'Essayez un autre nom ou une autre catégorie.')
                    : GridView(
                        // Hauteur fixe : photo, deux lignes de nom et prix tiennent même sur une carte étroite.
                        gridDelegate: SliverGridDelegateWithMaxCrossAxisExtent(
                            maxCrossAxisExtent: 180,
                            mainAxisExtent: 112 + MediaQuery.textScalerOf(context).scale(68),
                            mainAxisSpacing: 8,
                            crossAxisSpacing: 8),
                        padding: const EdgeInsets.all(12),
                        children: [for (final p in visible) _tile(p)]),
      ),
      SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: SizedBox(
            width: double.infinity,
            child: FilledButton(
                onPressed: _lines.isEmpty ? null : () => _openCart(tables),
                child: Text('Voir la commande ($_count) · ${money(_total)}')),
          ),
        ),
      ),
    ]);
  }
}

/// Point de vente ouvert depuis la liste des commandes.
class NewOrderScreen extends StatelessWidget {
  const NewOrderScreen({super.key});

  @override
  Widget build(BuildContext context) => Scaffold(
        appBar: AppBar(title: const Text('Nouvelle commande')),
        body: PosScreen(onSent: () => Navigator.of(context).pop()),
      );
}
