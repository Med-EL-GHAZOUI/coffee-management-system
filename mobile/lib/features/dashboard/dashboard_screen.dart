import 'package:flutter/material.dart';

import '../../core/async_list.dart';
import '../../core/theme.dart';
import '../../core/ui.dart';

const _days = ['lun.', 'mar.', 'mer.', 'jeu.', 'ven.', 'sam.', 'dim.'];

class DashboardScreen extends StatelessWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context) => Remote('/api/reports/dashboard', builder: (d) {
        final today = d['today'];
        final lowStock = d['lowStock'] as num;
        return [
          StatCard('Chiffre d\'affaires', money(today['revenue']),
              detail: _trend(today['revenue'], d['previousDayRevenue']), icon: Icons.trending_up),
          StatCard('Commandes payées', '${today['orders']}',
              detail: Text('${d['ordersInProgress']} en cours'), icon: Icons.assignment_turned_in_outlined),
          StatCard('Panier moyen', money(today['averageBasket']),
              detail: const Text('par commande payée'), icon: Icons.shopping_bag_outlined),
          StatCard('Dépenses du jour', money(today['expenses']),
              detail: const Text('sorties enregistrées'), icon: Icons.payments_outlined),
          StatCard('Tables occupées', '${d['occupiedTables']}',
              detail: Text('${d['availableTables']} disponibles'), icon: Icons.table_restaurant_outlined),
          StatCard('Stock faible', '$lowStock',
              detail: Text(lowStock == 0 ? 'Aucune alerte' : 'ingrédient(s) à réapprovisionner'),
              icon: Icons.warning_amber,
              alert: lowStock > 0),
          SectionCard('Ventes des 7 derniers jours (MAD)', children: [_Sales(d['lastSevenDays'])]),
          SectionCard('Meilleures ventes du jour', children: [
            if ((d['topProducts'] as List).isEmpty)
              const Text('Aucune vente pour le moment', style: TextStyle(color: cafeMuted)),
            for (final (rank, p) in (d['topProducts'] as List).indexed)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: CircleAvatar(
                    backgroundColor: cafeTint, foregroundColor: cafePrimary, child: Text('${rank + 1}')),
                title: Text(p['name']),
                subtitle: Text('${p['quantity']} vendu(s)'),
                trailing: Text(money(p['amount'])),
              ),
          ]),
        ];
      });

  /// Évolution du chiffre d'affaires par rapport à la veille.
  Widget _trend(num now, num before) {
    if (before == 0) return Text('Hier : ${money(before)}');
    final percent = ((now - before) * 100 / before).round();
    return Text('${percent > 0 ? '+' : ''}$percent % par rapport à hier',
        style: TextStyle(color: percent < 0 ? cafeRed : cafePrimary, fontWeight: FontWeight.bold));
  }
}

class StatCard extends StatelessWidget {
  const StatCard(this.title, this.value,
      {super.key, this.detail, this.icon, this.alert = false, this.highlight = false});
  final String title;
  final String value;
  final Widget? detail;
  final IconData? icon;
  final bool alert;
  final bool highlight;

  @override
  Widget build(BuildContext context) {
    final color = highlight ? Colors.white : (alert ? cafeRed : cafeText);
    final muted = highlight ? Colors.white70 : cafeMuted;
    return Card(
      color: highlight ? cafePrimary : (alert ? cafeRedTint : Colors.white),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Row(children: [
          Expanded(
            child: DefaultTextStyle.merge(
              style: TextStyle(color: muted, fontSize: 12),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, spacing: 4, children: [
                Text(title),
                Text(value, style: TextStyle(color: color, fontSize: 26, fontWeight: FontWeight.bold)),
                ?detail,
              ]),
            ),
          ),
          if (icon != null)
            CircleAvatar(
                radius: 22,
                backgroundColor: alert ? Colors.white : cafeTint,
                child: Icon(icon, color: alert ? cafeRed : cafePrimary)),
        ]),
      ),
    );
  }
}

class _Sales extends StatelessWidget {
  const _Sales(this.days);
  final List<dynamic> days;

  @override
  Widget build(BuildContext context) {
    final highest = days.fold<num>(0, (max, d) => d['revenue'] > max ? d['revenue'] as num : max);
    if (highest == 0) {
      return const Padding(
        padding: EdgeInsets.all(24),
        child: Text('Aucune vente sur les 7 derniers jours',
            textAlign: TextAlign.center, style: TextStyle(color: cafeMuted)),
      );
    }
    return SizedBox(
      height: 180,
      child: Row(crossAxisAlignment: CrossAxisAlignment.end, spacing: 6, children: [
        for (final day in days)
          Expanded(child: _bar(DateTime.parse('${day['day']}'.substring(0, 10)), day['revenue'], highest)),
      ]),
    );
  }

  Widget _bar(DateTime day, num revenue, num highest) =>
      Column(mainAxisAlignment: MainAxisAlignment.end, spacing: 4, children: [
        FittedBox(child: Text(revenue.round().toString(), style: const TextStyle(fontSize: 11))),
        Container(
          height: 130 * revenue / highest,
          decoration: const BoxDecoration(
              color: cafePrimary, borderRadius: BorderRadius.vertical(top: Radius.circular(8))),
        ),
        Text('${_days[day.weekday - 1]} ${day.day}',
            style: const TextStyle(fontSize: 11, color: cafeMuted)),
      ]);
}
