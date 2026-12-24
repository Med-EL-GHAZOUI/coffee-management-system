import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';
import '../../providers/providers.dart';
import '../../services/api_client.dart';

/// Écran de connexion : présentation de l'application au-dessus du formulaire.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key, required this.server, required this.onLogin});
  final String server;
  final Future<void> Function() onLogin;

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  late final _server = TextEditingController(text: widget.server);
  final _username = TextEditingController();
  final _password = TextEditingController();
  bool _busy = false;
  bool _visible = false;
  bool _showServer = false;

  @override
  void dispose() {
    _server.dispose();
    _username.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_busy || _username.text.trim().isEmpty || _password.text.isEmpty) return;
    setState(() => _busy = true);
    await attempt(context, () async {
      final api = ref.read(apiProvider)..baseUrl = _server.text;
      try {
        await api.login(_username.text.trim(), _password.text);
      } catch (_) {
        // Une adresse erronée est la cause la plus courante : on la rend visible.
        if (mounted) setState(() => _showServer = true);
        rethrow;
      }
      await widget.onLogin();
    });
    if (mounted) setState(() => _busy = false);
  }

  Future<void> _test() async {
    final address = ApiClient.normalize(_server.text);
    final reachable = await ref.read(apiProvider).reachable(address);
    if (mounted) toast(context, reachable ? 'Connecté à $address' : 'Injoignable : $address');
  }

  Widget _presentation() => AnnotatedRegion<SystemUiOverlayStyle>(
        // Icônes de la barre d'état en clair sur le fond foncé.
        value: SystemUiOverlayStyle.light,
        child: _banner(),
      );

  Widget _banner() => Container(
        width: double.infinity,
        // La carte du formulaire remonte sur le bas du bandeau.
        padding: EdgeInsets.fromLTRB(24, MediaQuery.paddingOf(context).top + 24, 24, 56),
        decoration: const BoxDecoration(
            gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [cafeDark, cafePrimary]),
            borderRadius: BorderRadius.vertical(bottom: Radius.circular(32))),
        child: Column(spacing: 16, children: [
          Container(
            decoration: const BoxDecoration(shape: BoxShape.circle, boxShadow: [
              BoxShadow(color: Color(0x73000000), blurRadius: 32, offset: Offset(0, 12))
            ]),
            child: Image.asset('assets/logo.png', width: 192, height: 192),
          ),
          const Text('Votre caisse, simple et fiable.',
              style: TextStyle(fontSize: 17, color: Color(0xFFF3E3CF))),
        ]),
      );

  Widget _form() => Container(
        padding: const EdgeInsets.all(24),
        decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(24),
            boxShadow: const [
              BoxShadow(color: Color(0x1F3B1A0B), blurRadius: 28, offset: Offset(0, 10))
            ]),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, spacing: 12, children: [
          const Text('Connexion',
              style: TextStyle(fontSize: 28, fontWeight: FontWeight.bold, color: cafeDark)),
          const Text('Entrez vos identifiants pour ouvrir la caisse',
              style: TextStyle(color: cafeMuted)),
          TextField(
              controller: _username,
              textInputAction: TextInputAction.next,
              decoration: const InputDecoration(labelText: "Nom d'utilisateur")),
          TextField(
              controller: _password,
              obscureText: !_visible,
              decoration: InputDecoration(
                  labelText: 'Mot de passe',
                  suffixIcon: IconButton(
                      tooltip: _visible ? 'Masquer' : 'Afficher',
                      icon: Icon(_visible ? Icons.visibility_off : Icons.visibility),
                      onPressed: () => setState(() => _visible = !_visible))),
              onSubmitted: (_) => _submit()),
          FilledButton(onPressed: _busy ? null : _submit, child: const Text('Se connecter')),
          TextButton.icon(
              icon: Icon(_showServer ? Icons.expand_less : Icons.dns_outlined),
              label: const Text('Serveur'),
              style: TextButton.styleFrom(foregroundColor: cafeMuted),
              onPressed: () => setState(() => _showServer = !_showServer)),
          if (_showServer) ...[
            TextField(
                controller: _server,
                keyboardType: TextInputType.url,
                autocorrect: false,
                decoration: const InputDecoration(
                    labelText: 'Adresse du serveur',
                    helperText: 'Sur place : http://192.168.…:8080 · À distance : https://….ts.net',
                    helperMaxLines: 2)),
            TextButton(onPressed: _test, child: const Text('Tester la connexion')),
          ],
        ]),
      );

  @override
  Widget build(BuildContext context) => Scaffold(
        backgroundColor: cafeCream,
        body: ListView(padding: EdgeInsets.zero, children: [
          _presentation(),
          // Translation seule : la hauteur réservée ne change pas, d'où la marge basse réduite.
          Transform.translate(
            offset: const Offset(0, -32),
            child: Padding(padding: const EdgeInsets.symmetric(horizontal: 20), child: _form()),
          ),
        ]),
      );
}
