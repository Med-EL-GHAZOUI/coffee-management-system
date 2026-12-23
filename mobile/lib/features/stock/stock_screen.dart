import 'package:flutter/material.dart';

import '../../core/async_list.dart';

class StockScreen extends StatelessWidget {
  const StockScreen({super.key});

  @override
  Widget build(BuildContext context) => Remote('/api/inventory/ingredients', builder: (items) => [
        for (final i in items)
          Card(
            child: ListTile(
              title: Text(i['name']),
              subtitle: Text('Seuil : ${i['minimumQuantity']} ${i['unit']}'),
              trailing: Text('${i['currentQuantity']} ${i['unit']}',
                  style: TextStyle(fontSize: 16, color: i['low'] == true ? Colors.red : null)),
            ),
          ),
      ]);
}
