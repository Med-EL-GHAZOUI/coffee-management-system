import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../providers/providers.dart';

/// Écran de connexion : présentation de l'application au-dessus du formulaire.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key, required this.onLogin});
  final Future<void> Function() onLogin;

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  final _username = TextEditingController();
  final _password = TextEditingController();
  bool _busy = false;
  bool _visible = false;

  @override
  void dispose() {
    _username.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (_busy || _username.text.trim().isEmpty || _password.text.isEmpty) return;
    setState(() => _busy = true);
    await attempt(context, () async {
      await ref.read(apiProvider).login(_username.text.trim(), _password.text);
      await widget.onLogin();
    });
    if (mounted) setState(() => _busy = false);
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
