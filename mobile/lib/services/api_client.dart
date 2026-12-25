import 'dart:async';
import 'dart:typed_data';

import 'package:dio/dio.dart';

class ApiException implements Exception {
  ApiException(this.message, [this.status]);
  final String message;
  final int? status;
  @override
  String toString() => message;
}

/// Le serveur n'a pas répondu : on peut basculer en mode hors ligne.
class OfflineException extends ApiException {
  OfflineException() : super('Serveur injoignable');
}

/// Stockage des jetons (implémenté par le stockage sécurisé, simulé dans les tests).
abstract class TokenStore {
  Future<String?> read();
  Future<void> write(String? refreshToken);
}

class ApiClient {
  ApiClient(this.tokens, {Dio? dio}) : _dio = dio ?? Dio() {
    _dio.options
      ..connectTimeout = const Duration(seconds: 4)
      ..receiveTimeout = const Duration(seconds: 15)
      ..sendTimeout = const Duration(seconds: 15);
  }

  final TokenStore tokens;
  final Dio _dio;
  String? accessToken;
  Map<String, dynamic>? user;
  Future<bool>? _refreshing;

  /// Appelé à chaque session renouvelée, pour mémoriser l'utilisateur.
  Future<void> Function(Map<String, dynamic> user)? onUser;

  /// Appelé quand le serveur refuse la session en cours d'utilisation.
  void Function()? onSessionExpired;

  String get baseUrl => _dio.options.baseUrl;
  set baseUrl(String url) => _dio.options.baseUrl = normalize(url);

  bool can(String permission) => (user?['permissions'] as List?)?.contains(permission) ?? false;

  Future<void> login(String username, String password) async {
    await _store(await _send('POST', '/api/auth/login',
        {'username': username, 'password': password}, null));
  }

  /// Reprend la session enregistrée ; false s'il faut se reconnecter.
  Future<bool> restore() => _refresh();

  /// Reprend la session sans attendre le réseau : le jeton est renouvelé en arrière-plan.
  Future<bool> resume(Map<String, dynamic> cachedUser) async {
    if (await tokens.read() == null) return false;
    user = cachedUser;
    unawaited(_refresh().then<void>((_) {}, onError: (_) {}));
    return true;
  }

  Future<void> logout() async {
    try {
      await request('POST', '/api/auth/logout');
    } on ApiException {
      // La session locale est effacée même sans réseau.
    }
    accessToken = null;
    user = null;
    await tokens.write(null);
  }

  Future<dynamic> get(String path) => request('GET', path);
  Future<dynamic> post(String path, [Object? body]) => request('POST', path, body);
  Future<dynamic> put(String path, [Object? body]) => request('PUT', path, body);
  Future<dynamic> delete(String path) => request('DELETE', path);

  /// Réponse en texte brut (ticket de caisse).
  Future<String> text(String path) async =>
      await request('GET', path, null, ResponseType.plain) as String;

  /// Interroge un serveur sans changer d'adresse ni de session.
  Future<bool> reachable([String? url]) async {
    try {
      await _dio.get<dynamic>('${url == null ? baseUrl : normalize(url)}/api/health');
      return true;
    } on DioException {
      return false;
    }
  }

  /// Complète une adresse saisie sans « http » : https pour l'accès à distance, http sur le réseau local.
  static String normalize(String url) {
    var clean = url.trim().replaceAll(RegExp(r'/+$'), '');
    if (clean.isNotEmpty && !clean.contains('://')) {
      clean = '${clean.endsWith('.ts.net') ? 'https' : 'http'}://$clean';
    }
    return clean;
  }

  /// Contenu binaire (photo d'un produit), avec le même renouvellement de session.
  Future<List<int>> bytes(String path) async =>
      await request('GET', path, null, ResponseType.bytes) as List<int>;

  Future<dynamic> request(String method, String path, [Object? body, ResponseType? type]) async {
    // Session reprise : attendre le premier jeton (hors ligne, l'appelant lit son cache).
    if (accessToken == null && user != null) await _refresh();
    try {
      return await _send(method, path, body, accessToken, type);
    } on ApiException catch (e) {
      if (e.status != 401 || !await _refresh()) rethrow;
      return _send(method, path, body, accessToken, type);
    }
  }

  /// Un seul échange à la fois : le jeton de rafraîchissement est à usage unique.
  Future<bool> _refresh() => _refreshing ??= _doRefresh().whenComplete(() => _refreshing = null);

  Future<bool> _doRefresh() async {
    final token = await tokens.read();
    if (token == null) return false;
    try {
      await _store(await _send('POST', '/api/auth/refresh', {'refreshToken': token}, null));
      return true;
    } on OfflineException {
      rethrow;
    } on ApiException catch (e) {
      // Une panne du serveur ou du tunnel ne ferme pas la session.
      if ((e.status ?? 0) >= 500) throw OfflineException();
      await tokens.write(null);
      if (user != null) {
        accessToken = null;
        user = null;
        onSessionExpired?.call();
      }
      return false;
    }
  }

  Future<void> _store(dynamic data) async {
    accessToken = data['accessToken'] as String;
    user = Map<String, dynamic>.from(data['user'] as Map);
    await tokens.write(data['refreshToken'] as String);
    await onUser?.call(user!);
  }

  Future<dynamic> _send(String method, String path, Object? body, String? token,
      [ResponseType? type]) async {
    try {
      final response = await _dio.request<dynamic>(path,
          data: body,
          options: Options(
              method: method,
              responseType: type,
              contentType: body is Uint8List ? 'application/octet-stream' : null,
              headers: token == null ? null : {'Authorization': 'Bearer $token'}));
      return response.data;
    } on DioException catch (e) {
      final response = e.response;
      if (response == null) throw OfflineException();
      final data = response.data;
      final detail = data is Map ? data['detail'] as String? : null;
      throw ApiException(
          response.statusCode == 403 ? 'Accès refusé' : detail ?? 'Erreur ${response.statusCode}',
          response.statusCode);
    }
  }
}
