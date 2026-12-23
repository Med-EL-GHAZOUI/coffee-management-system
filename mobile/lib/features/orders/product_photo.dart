import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../providers/providers.dart';

/// L'URL change à chaque nouvel envoi : le résultat peut être gardé tel quel.
/// Un échec n’est pas gardé ; Riverpod réessaie tant que la vignette est affichée.
final _photoProvider = FutureProvider.autoDispose.family<Uint8List, String>((ref, path) async {
  final data = Uint8List.fromList(await ref.watch(apiProvider).bytes(path));
  ref.keepAlive();
  return data;
});

/// Vignette d'un produit : photo envoyée au serveur ou URL externe.
class ProductPhoto extends ConsumerWidget {
  const ProductPhoto(this.url, {super.key});
  final String? url;

  static const _size = 48.0;
  static const _placeholder = SizedBox.square(dimension: _size, child: Icon(Icons.local_cafe));

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final url = this.url ?? '';
    final ImageProvider image;
    if (url.startsWith('/api/')) {
      final data = ref.watch(_photoProvider(url)).value;
      if (data == null) return _placeholder;
      image = MemoryImage(data);
    } else if (url.startsWith('http://') || url.startsWith('https://')) {
      image = NetworkImage(url);
    } else {
      return _placeholder;
    }
    return ClipRRect(
      borderRadius: BorderRadius.circular(8),
      child: Image(
        image: ResizeImage(image, width: 144),
        width: _size,
        height: _size,
        fit: BoxFit.cover,
        errorBuilder: (_, _, _) => _placeholder,
      ),
    );
  }
}
