import 'dart:async';

import 'package:web_socket_channel/web_socket_channel.dart';

/// Client STOMP minimal : à chaque message, [onSignal] déclenche un rechargement par l'API.
class Realtime {
  Realtime({required this.baseUrl, required this.token, required this.permissions, required this.onSignal});

  final String baseUrl;
  final String? Function() token;
  final List<String> permissions;
  final void Function() onSignal;

  WebSocketChannel? _channel;
  Timer? _retry;
  bool _closed = false;

  Future<void> connect() async {
    if (_closed) return;
    if (token() == null) {
      // Session encore en cours de reprise.
      _retry = Timer(const Duration(seconds: 1), connect);
      return;
    }
    try {
      final channel = WebSocketChannel.connect(Uri.parse('${baseUrl.replaceFirst('http', 'ws')}/ws'));
      await channel.ready;
      _channel = channel;
      channel.stream.listen(_receive, onDone: _reconnect, onError: (_) => _reconnect());
      _send('CONNECT', {
        'accept-version': '1.2',
        'host': 'cafe',
        'Authorization': 'Bearer ${token()}',
      });
    } catch (_) {
      _reconnect();
    }
  }

  void _receive(dynamic data) {
    final frame = data as String;
    if (frame.startsWith('CONNECTED')) {
      final topics = ['/topic/orders', for (final p in permissions) '/topic/notifications.$p'];
      for (var i = 0; i < topics.length; i++) {
        _send('SUBSCRIBE', {'id': 's$i', 'destination': topics[i]});
      }
    } else if (frame.startsWith('MESSAGE')) {
      onSignal();
    }
  }

  void _send(String command, Map<String, String> headers) {
    final head = headers.entries.map((e) => '${e.key}:${e.value}').join('\n');
    _channel?.sink.add('$command\n$head\n\n\u0000');
  }

  void _reconnect() {
    if (_closed || (_retry?.isActive ?? false)) return;
    _retry = Timer(const Duration(seconds: 10), connect);
  }

  void close() {
    _closed = true;
    _retry?.cancel();
    _channel?.sink.close();
  }
}
