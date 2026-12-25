import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

import '../../core/async_list.dart';
import '../../core/form.dart';
import '../../core/labels.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';
import '../../services/api_client.dart';
import '../orders/product_photo.dart';
import 'crud_screen.dart';

/// Définition des écrans de gestion, avec les mêmes champs et actions que le desktop.
class Management {
  Management(this.ref);
  final WidgetRef ref;

  ApiClient get _api => ref.read(apiProvider);

  void _reload() => ref.read(revisionProvider.notifier).bump();

  Future<void> _send(BuildContext context, Future<dynamic> Function() request) =>
      attempt(context, () async {
        await request();
        _reload();
      });

  Future<void> _form(BuildContext context, String title, List<Field> fields,
      Future<dynamic> Function(Map<String, dynamic>) submit,
      {dynamic row}) async {
    if (await openForm(context, title, fields, (values) async => await submit(values), row: row)) {
      _reload();
    }
  }

  Future<Map<String, String>> _choices(String path, [String labelField = 'name']) async => {
        for (final n in await _api.get(path) as List) '${n[labelField]}': '${n['id']}',
      };

  RowAction _delete(String path, {bool Function(dynamic row)? visible}) =>
      RowAction('Supprimer', Icons.delete_outline, danger: true, visible: visible, (context, row) async {
        if (await confirm(context, 'Confirmer la suppression ?') && context.mounted) {
          await _send(context, () => _api.delete('$path/${row['id']}'));
        }
      });

  Widget _simple(String path, List<Field> fields,
          {required String Function(dynamic) title,
          required String Function(dynamic) subtitle,
          bool deletable = false}) =>
      CrudScreen(path,
          title: title,
          subtitle: subtitle,
          add: (context) => _form(context, 'Ajouter', fields, (v) => _api.post(path, v)),
          actions: [
            RowAction(
                'Modifier',
                Icons.edit_outlined,
                (context, row) => _form(
                    context, 'Modifier', fields, (v) => _api.put('$path/${row['id']}', v),
                    row: row)),
            if (deletable) _delete(path),
          ]);

  Widget categories() => _simple(
      '/api/categories',
      const [
        Field('name', 'Nom'),
        Field('position', 'Ordre', Kind.number),
        Field('active', 'Active', Kind.check),
      ],
      title: (c) => c['name'],
      subtitle: (c) => 'Ordre ${c['position']} · ${c['active'] == true ? 'Active' : 'Inactive'}',
      deletable: true);

  Widget supplements() => _simple(
      '/api/supplements',
      const [
        Field('name', 'Nom'),
        Field('price', 'Prix', Kind.number),
        Field('active', 'Actif', Kind.check),
      ],
      title: (s) => s['name'],
      subtitle: (s) => '${money(s['price'])} · ${s['active'] == true ? 'Actif' : 'Inactif'}');

  Widget tableSetup() => _simple(
      '/api/tables',
      const [
        Field('tableNumber', 'Numéro'),
        Field('area', 'Zone', Kind.optional),
        Field('capacity', 'Places', Kind.number),
      ],
      title: (t) => 'Table ${t['tableNumber']}',
      subtitle: (t) => [t['area'], '${t['capacity']} places', label(t['status'])]
          .where((part) => part != null && part != '')
          .join(' · '),
      deletable: true);

  Widget suppliers() => _simple(
      '/api/suppliers',
      const [
        Field('name', 'Nom'),
        Field('phone', 'Téléphone', Kind.optional),
        Field('email', 'E-mail', Kind.optional),
        Field('address', 'Adresse', Kind.optional),
        Field('active', 'Actif', Kind.check),
      ],
      title: (s) => s['name'],
      subtitle: (s) => [s['phone'], s['email']].where((part) => part != null && part != '').join(' · '));

  // Produits

  List<Field> get _productFields => [
        const Field('name', 'Nom'),
        Field('categoryId', 'Catégorie', Kind.choice, () => _choices('/api/categories')),
        const Field('description', 'Description', Kind.optional),
        const Field('salePrice', 'Prix de vente', Kind.number),
        const Field('purchasePrice', "Prix d'achat", Kind.number),
        const Field('promoPrice', 'Prix promo', Kind.number),
        const Field('promoUntil', "Promo jusqu'au", Kind.date),
        const Field('imageUrl', 'Image (URL)', Kind.optional),
        const Field('available', 'Disponible', Kind.check),
        Field('variants', 'Tailles (Petit:0, Grand:5)', Kind.text, null, _variantsText),
      ];

  static String _variantsText(dynamic product) =>
      [for (final v in product?['variants'] ?? const []) '${v['name']}:${v['priceDelta']}'].join(', ');

  /// « nom:valeur, nom:valeur » → paires.
  static Map<String, String> _pairs(String text) => {
        for (final part in text.split(','))
          if (part.lastIndexOf(':') > 0)
            part.substring(0, part.lastIndexOf(':')).trim():
                part.substring(part.lastIndexOf(':') + 1).trim(),
      };

  Map<String, dynamic> _withVariants(Map<String, dynamic> values, dynamic product) => {
        ...values,
        'variants': [
          for (final entry in _pairs(values['variants'] as String).entries)
            {
              for (final v in product?['variants'] ?? const [])
                if ('${v['name']}'.toLowerCase() == entry.key.toLowerCase()) 'id': v['id'],
              'name': entry.key,
              'priceDelta': entry.value,
              'active': true,
            },
        ],
      };

  Widget products() => CrudScreen('/api/products',
          title: (p) => p['name'],
          subtitle: (p) => '${p['categoryName']} · ${money(p['currentPrice'])}'
              '${p['available'] == true ? '' : ' · Indisponible'}',
          leading: (p) => ProductPhoto(p['imageUrl'] as String?),
          add: (context) => _form(context, 'Nouveau produit', _productFields,
              (v) => _api.post('/api/products', _withVariants(v, null))),
          actions: [
            RowAction(
                'Modifier',
                Icons.edit_outlined,
                (context, row) => _form(context, 'Produit', _productFields,
                    (v) => _api.put('/api/products/${row['id']}', _withVariants(v, row)),
                    row: row)),
            RowAction('Photo', Icons.photo_outlined, _photo),
            RowAction('Retirer la photo', Icons.hide_image_outlined,
                danger: true,
                visible: (p) => (p['imageUrl'] as String? ?? '').isNotEmpty, (context, row) async {
              if (await confirm(context, 'Retirer la photo de ${row['name']} ?') && context.mounted) {
                await _send(context, () => _api.delete('/api/products/${row['id']}/photo'));
              }
            }),
            RowAction('Recette', Icons.menu_book_outlined, _recipe),
            _delete('/api/products'),
          ]);

  Future<void> _photo(BuildContext context, dynamic product) async {
    final source = await choose(context, 'Photo de ${product['name']}',
        {'Galerie': ImageSource.gallery, 'Appareil photo': ImageSource.camera},
        icon: (s) => s == ImageSource.camera ? Icons.photo_camera_outlined : Icons.photo_library_outlined);
    if (source == null || !context.mounted) return;
    await _send(context, () async {
      // Réduite à l'envoi : le serveur refuse au-delà de 5 Mo.
      final file = await ImagePicker().pickImage(source: source, maxWidth: 1600, imageQuality: 85);
      if (file != null) {
        await _api.put('/api/products/${product['id']}/photo', await file.readAsBytes());
      }
    });
  }

  Future<void> _recipe(BuildContext context, dynamic product) => attempt(context, () async {
        final path = '/api/inventory/recipes/${product['id']}';
        final recipe = await _api.get(path) as List;
        final ingredients = await _api.get('/api/inventory/ingredients') as List;
        if (!context.mounted) return;
        final text = await prompt(context, 'Recette de ${product['name']}',
            hint: 'Ingrédient:quantité, séparés par des virgules',
            initial: [
              for (final line in recipe)
                if (line['variantId'] == null) '${line['name']}:${line['quantity']}'
            ].join(', '),
            maxLines: 5);
        if (text == null) return;
        final ids = {for (final i in ingredients) '${i['name']}'.toLowerCase(): i['id']};
        final items = <Map<String, Object?>>[];
        for (final entry in _pairs(text).entries) {
          final id = ids[entry.key.toLowerCase()];
          if (id == null) {
            if (context.mounted) toast(context, 'Ingrédient inconnu : ${entry.key}');
            return;
          }
          items.add({'ingredientId': id, 'quantity': entry.value});
        }
        await _api.put(path, {'items': items});
        _reload();
      });

  // Stock et achats

  static const _ingredientFields = [
    Field('name', 'Nom'),
    Field('unit', 'Unité'),
    Field('minimumQuantity', "Seuil d'alerte", Kind.number),
  ];

  Widget stock({required bool editable}) => CrudScreen('/api/inventory/ingredients',
          title: (i) => i['name'],
          subtitle: (i) => 'Seuil : ${i['minimumQuantity']} ${i['unit']}',
          trailing: (i) => i['low'] == true
              ? Pill.alert('${i['currentQuantity']} ${i['unit']}')
              : Pill('${i['currentQuantity']} ${i['unit']}'),
          add: editable
              ? (context) => _form(context, 'Ingrédient', _ingredientFields,
                  (v) => _api.post('/api/inventory/ingredients', v))
              : null,
          actions: [
            if (editable) ...[
              RowAction(
                  'Modifier',
                  Icons.edit_outlined,
                  (context, row) => _form(context, 'Ingrédient', _ingredientFields,
                      (v) => _api.put('/api/inventory/ingredients/${row['id']}', v),
                      row: row)),
              RowAction(
                  'Mouvement',
                  Icons.swap_vert,
                  (context, row) => _form(
                      context,
                      row['name'],
                      [
                        Field(
                            'type',
                            'Type',
                            Kind.choice,
                            () async => {
                                  'Entrée': 'IN',
                                  'Sortie': 'OUT',
                                  'Inventaire (quantité comptée)': 'ADJUSTMENT',
                                },
                            (_) => 'IN'),
                        const Field('quantity', 'Quantité', Kind.number),
                        const Field('reason', 'Motif', Kind.optional),
                      ],
                      (v) => _api.post('/api/inventory/ingredients/${row['id']}/movements', v))),
            ],
          ]);

  Widget purchases() => CrudScreen('/api/purchases',
          title: (p) => '${p['supplier']} · ${money(p['total'])}',
          subtitle: (p) => [
            label(p['status']),
            if (p['invoiceNumber'] != null) 'Facture ${p['invoiceNumber']}',
            if (p['invoicePaid'] == true) 'Payée',
          ].join(' · '),
          addLabel: 'Commander',
          add: (context) => _form(
              context,
              'Commande fournisseur',
              [
                Field('supplierId', 'Fournisseur', Kind.choice, () => _choices('/api/suppliers')),
                Field('ingredientId', 'Ingrédient', Kind.choice,
                    () => _choices('/api/inventory/ingredients')),
                const Field('quantity', 'Quantité', Kind.number),
                const Field('unitPrice', 'Prix unitaire', Kind.number),
              ],
              (v) => _api.post('/api/purchases', {
                    'supplierId': v['supplierId'],
                    'items': [
                      {
                        'ingredientId': v['ingredientId'],
                        'quantity': v['quantity'],
                        'unitPrice': v['unitPrice'],
                      }
                    ],
                  })),
          actions: [
            RowAction('Réceptionner', Icons.inventory_outlined,
                (context, row) => _send(context, () => _api.post('/api/purchases/${row['id']}/receive'))),
            RowAction(
                'Facture',
                Icons.receipt_outlined,
                (context, row) => _form(
                    context,
                    'Facture',
                    const [Field('invoiceNumber', 'Numéro'), Field('paid', 'Payée', Kind.check)],
                    (v) => _api.put('/api/purchases/${row['id']}/invoice', v))),
          ]);

  // Gestion

  Widget expenses() => CrudScreen('/api/expenses',
      title: (e) => '${e['category']} · ${money(e['amount'])}',
      subtitle: (e) => '${e['date']} · ${e['description']} · ${e['user']}',
      add: (context) => _form(
          context,
          'Dépense',
          [
            const Field('category', 'Catégorie'),
            const Field('description', 'Description'),
            const Field('amount', 'Montant', Kind.number),
            Field('paidFromCash', 'Payée depuis la caisse', Kind.check, null, (_) => 'false'),
          ],
          (v) => _api.post('/api/expenses', v)));

  List<Field> _employeeFields({required bool creation}) => [
        const Field('fullName', 'Nom complet'),
        if (creation) const Field('username', 'Identifiant'),
        if (creation)
          const Field('password', 'Mot de passe (8 min.)', Kind.password)
        else ...[
          const Field('active', 'Actif', Kind.check),
          const Field('newPassword', 'Nouveau mot de passe', Kind.password),
        ],
        Field(
            'role',
            'Rôle',
            Kind.choice,
            // Le compte super admin est unique : son rôle n'est pas proposé.
            () async => {
                  for (final r in roleLabels.entries)
                    if (r.key != 'SUPER_ADMIN') r.value: r.key
                },
            (row) => row == null ? 'WAITER' : '${(row['roles'] as List).first}'),
      ];

  static Map<String, dynamic> _withRoles(Map<String, dynamic> values) =>
      {...values, 'roles': [values['role']]}..remove('role');

  Widget employees() => CrudScreen('/api/users',
          title: (u) => u['fullName'],
          subtitle: (u) => '${u['username']} · '
              '${[for (final r in u['roles']) roleLabels[r] ?? r].join(', ')}',
          trailing: (u) => u['active'] == true ? const Pill('Actif') : const Pill.alert('Inactif'),
          add: (context) => _form(context, 'Nouvel employé', _employeeFields(creation: true),
              (v) => _api.post('/api/users', _withRoles(v))),
          actions: [
            RowAction(
                'Modifier',
                Icons.edit_outlined,
                (context, row) => _form(context, 'Employé', _employeeFields(creation: false),
                    (v) => _api.put('/api/users/${row['id']}', _withRoles(v)),
                    row: row)),
            _delete('/api/users',
                visible: (u) => !(u['roles'] as List).contains('ADMIN')),
          ]);
}
