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
      await api.login(_username.text.trim(), _password.text);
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
        padding: EdgeInsets.fromLTRB(24, MediaQuery.paddingOf(context).top + 24, 24, 32),
        decoration: const BoxDecoration(
            gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [cafeDark, cafeGreen]),
            borderRadius: BorderRadius.vertical(bottom: Radius.circular(32))),
        child: Column(spacing: 8, children: [
          Container(
            padding: const EdgeInsets.all(3),
            decoration: BoxDecoration(
                border: Border.all(color: cafeOrange, width: 3),
                borderRadius: BorderRadius.circular(24)),
            child: Image.asset('assets/logo.png', width: 80, height: 80),
          ),
          const Text('Café Manager',
              style: TextStyle(fontSize: 30, fontWeight: FontWeight.bold, color: Colors.white)),
          const Text('Votre caisse, simple et fiable.', style: TextStyle(color: Color(0xFFDBE6DC))),
        ]),
      );

  @override
  Widget build(BuildContext context) => Scaffold(
        backgroundColor: Colors.white,
        body: ListView(padding: EdgeInsets.zero, children: [
          _presentation(),
          Padding(
            padding: const EdgeInsets.all(24),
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
              TextField(
                  controller: _server,
                  keyboardType: TextInputType.url,
                  autocorrect: false,
                  decoration: const InputDecoration(
                      labelText: 'Adresse du serveur',
                      helperText: 'Sur place : http://192.168.…:8080 · À distance : https://….ts.net',
                      helperMaxLines: 2)),
              TextButton(onPressed: _test, child: const Text('Tester la connexion')),
            ]),
          ),
        ]),
      );
}
