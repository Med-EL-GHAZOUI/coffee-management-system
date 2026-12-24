import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/theme.dart';
import '../../providers/providers.dart';

/// L'URL change à chaque nouvel envoi : le résultat peut être gardé tel quel.
/// Un échec n’est pas gardé : nouvel essai au prochain affichage.
final _photoProvider = FutureProvider.autoDispose.family<Uint8List, String>((ref, path) async {
  final data = Uint8List.fromList(await ref.watch(apiProvider).bytes(path));
  ref.keepAlive();
  return data;
});

/// Vignette d'un produit : photo envoyée au serveur ou URL externe.
class ProductPhoto extends ConsumerWidget {
  const ProductPhoto(this.url, {super.key, this.size = 48});
  final String? url;
  final double size;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final url = this.url ?? '';
    final placeholder = SizedBox.square(dimension: size, child: const Icon(Icons.local_cafe, color: cafePrimary));
    final ImageProvider image;
    if (url.startsWith('/api/')) {
      final data = ref.watch(_photoProvider(url)).valueOrNull;
      if (data == null) return placeholder;
      image = MemoryImage(data);
    } else if (url.startsWith('http://') || url.startsWith('https://')) {
      image = NetworkImage(url);
    } else {
      return placeholder;
    }
    return ClipRRect(
      borderRadius: BorderRadius.circular(8),
      child: Image(
        image: ResizeImage(image, width: (size * 3).round()),
        width: size,
        height: size,
        fit: BoxFit.cover,
        errorBuilder: (_, _, _) => placeholder,
      ),
    );
  }
}
