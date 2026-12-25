import 'package:cafe_mobile/services/api_client.dart';
import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';

class _Tokens implements TokenStore {
  String? value = 'jeton';
  @override
  Future<String?> read() async => value;
  @override
  Future<void> write(String? refreshToken) async => value = refreshToken;
}

/// Client dont chaque requête échoue avec [status] (null : serveur injoignable).
ApiClient _client(_Tokens tokens, int? status) => ApiClient(tokens,
    dio: Dio()
      ..interceptors.add(InterceptorsWrapper(
          onRequest: (options, handler) => handler.reject(DioException(
              requestOptions: options,
              response: status == null
                  ? null
                  : Response(requestOptions: options, statusCode: status))))));

void main() {
  for (final status in [null, 502]) {
    test('session reprise malgré un serveur indisponible ($status)', () async {
      final tokens = _Tokens();
      final api = _client(tokens, status);
      expect(await api.resume({'fullName': 'Test'}), isTrue);
      await expectLater(api.get('/api/orders'), throwsA(isA<OfflineException>()));
      expect(api.user, isNotNull);
      expect(tokens.value, 'jeton');
    });
  }

  test('session refusée par le serveur : retour à la connexion', () async {
    final tokens = _Tokens();
    var expired = false;
    final api = _client(tokens, 401)..onSessionExpired = () => expired = true;
    await api.resume({'fullName': 'Test'});
    await expectLater(api.get('/api/orders'), throwsA(isA<ApiException>()));
    expect(expired, isTrue);
    expect(tokens.value, isNull);
  });
}
