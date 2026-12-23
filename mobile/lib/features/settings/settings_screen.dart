import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/labels.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';

const appVersion = '1.0.0';

class SettingsScreen extends ConsumerStatefulWidget {
  const SettingsScreen({super.key, required this.onLogout});
  final Future<void> Function() onLogout;

  @override
  ConsumerState<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends ConsumerState<SettingsScreen> {
  final _current = TextEditingController();
  final _next = TextEditingController();
  bool? _reachable;
  bool _testing = true;

  @override
  void initState() {
    super.initState();
    _test();
  }

  @override
  void dispose() {
    _current.dispose();
    _next.dispose();
    super.dispose();
  }

  Future<void> _test() async {
    setState(() => _testing = true);
    final reachable = await ref.read(apiProvider).reachable();
    if (mounted) {
      setState(() {
        _reachable = reachable;
        _testing = false;
      });
    }
  }

  Widget _account() {
    final user = ref.watch(apiProvider).user;
    final name = '${user?['fullName'] ?? ''}';
    final roles = [for (final r in user?['roles'] as List? ?? const []) roleLabels[r] ?? r];
    return SectionCard('Mon compte', children: [
      ListTile(
        contentPadding: EdgeInsets.zero,
        leading: CircleAvatar(
            backgroundColor: cafeTint,
            foregroundColor: cafeGreen,
            child: Text(name.isEmpty ? '?' : name[0].toUpperCase())),
        title: Text(name),
        subtitle: Text('Identifiant : ${user?['username'] ?? ''}\n${roles.join(', ')}'),
      ),
    ]);
  }

  Future<void> _toggleCash(bool open) async {
    final amount = await prompt(context, open ? 'Fermer la caisse' : 'Ouvrir la caisse',
        hint: open ? 'Espèces comptées dans la caisse (MAD)' : 'Fond de caisse au départ (MAD)',
        keyboard: const TextInputType.numberWithOptions(decimal: true));
    if (amount == null || !mounted) return;
    await attempt(context, () async {
      final session = await ref.read(apiProvider).post(
          open ? '/api/cash/close' : '/api/cash/open', {'amount': amount.replaceAll(',', '.')});
      if (open && mounted) toast(context, 'Caisse fermée · écart : ${money(session['difference'])}');
      ref.read(revisionProvider.notifier).bump();
    });
  }

  Widget _cash() {
    final current = ref.watch(fetchProvider('/api/cash/current')).valueOrNull?.data;
    final open = current?['session'] != null;
    return SectionCard('Caisse', children: [
      Text(current == null
          ? 'État inconnu'
          : open
              ? 'Caisse ouverte · montant attendu : ${money(current['expectedAmount'])}'
              : 'Caisse fermée'),
      FilledButton(
          onPressed: current == null ? null : () => _toggleCash(open),
          child: Text(open ? 'Fermer la caisse' : 'Ouvrir la caisse')),
    ]);
  }

  Widget _password() => SectionCard('Mot de passe', children: [
        TextField(
            controller: _current,
            obscureText: true,
            decoration: const InputDecoration(labelText: 'Mot de passe actuel')),
        TextField(
            controller: _next,
            obscureText: true,
            decoration: const InputDecoration(labelText: 'Nouveau mot de passe (8 caractères min.)')),
        OutlinedButton(
            onPressed: () => attempt(context, () async {
                  await ref.read(apiProvider).post('/api/auth/password',
                      {'currentPassword': _current.text, 'newPassword': _next.text});
                  _current.clear();
                  _next.clear();
                  if (mounted) toast(context, 'Mot de passe modifié');
                }),
            child: const Text('Modifier')),
      ]);

  Widget _server() {
    final address = ref.watch(apiProvider).baseUrl;
    final remote = Uri.tryParse(address)?.host.endsWith('.ts.net') ?? false;
    return SectionCard('Serveur et accès à distance', children: [
      Text(address),
      Text(
          remote
              ? 'Accès à distance (Tailscale Funnel) : fonctionne depuis n\'importe quel réseau.'
              : 'Adresse locale : hors du café, saisissez l\'adresse « https://….ts.net » affichée dans '
                  'Paramètres → Accès à distance sur le PC serveur.',
          style: const TextStyle(color: cafeMuted, fontSize: 12)),
      const Text('L\'adresse se modifie sur l\'écran de connexion.',
          style: TextStyle(color: cafeMuted, fontSize: 12)),
      Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        OutlinedButton(onPressed: _testing ? null : _test, child: const Text('Tester la connexion')),
        OutlinedButton(
            onPressed: () async {
              await Clipboard.setData(ClipboardData(text: address));
              if (mounted) toast(context, 'Adresse copiée');
            },
            child: const Text('Copier l\'adresse')),
        _testing
            ? const Pill('Test en cours…')
            : _reachable == true
                ? const Pill('Connecté')
                : const Pill.alert('Injoignable'),
      ]),
    ]);
  }

  Widget _synchronization() {
    final store = ref.watch(storeProvider);
    ref.watch(revisionProvider);
    return FutureBuilder(
      future: store.pending(),
      builder: (context, snapshot) {
        final pending = snapshot.data ?? const <Map<String, Object?>>[];
        return SectionCard('Synchronisation', children: [
          if (pending.isEmpty) const Text('Aucune opération hors ligne en attente'),
          for (final p in pending)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text('${p['type']}'),
              subtitle: p['error'] == null ? null : Text('Refusée : ${p['error']}'),
              trailing: TextButton(
                onPressed: () async {
                  if (!await confirm(context, 'Abandonner définitivement cette opération ?')) return;
                  await store.remove(p['operation_id'] as String);
                  ref.read(revisionProvider.notifier).bump();
                },
                child: const Text('Abandonner'),
              ),
            ),
          OutlinedButton(
              onPressed: pending.isEmpty
                  ? null
                  : () => attempt(context, () async {
                        final remaining = await ref.read(syncProvider).flush();
                        ref.read(revisionProvider.notifier).bump();
                        if (context.mounted) {
                          toast(context,
                              remaining == 0 ? 'Tout est synchronisé' : '$remaining opération(s) en attente');
                        }
                      }),
              child: const Text('Synchroniser maintenant')),
        ]);
      },
    );
  }

  Widget _about() => SectionCard('À propos', children: [
        const Text('Café Manager $appVersion'),
        FutureBuilder(
          future: ref.read(storeProvider).deviceId(),
          builder: (context, snapshot) => Text('Identifiant de cet appareil : ${snapshot.data ?? '…'}',
              style: const TextStyle(color: cafeMuted, fontSize: 12)),
        ),
      ]);

  @override
  Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(12), children: [
        _account(),
        if (ref.watch(apiProvider).can('CASH_MANAGE')) _cash(),
        _password(),
        _server(),
        _synchronization(),
        _about(),
        OutlinedButton(onPressed: widget.onLogout, child: const Text('Se déconnecter')),
      ]);
}
