/// Traduction des valeurs de l'API affichées telles quelles.
const _french = {
  'PENDING': 'En attente',
  'PREPARING': 'En préparation',
  'READY': 'Prête',
  'SERVED': 'Servie',
  'COMPLETED': 'Terminée',
  'ORDERED': 'Commandé',
  'RECEIVED': 'Reçu',
  'CANCELLED': 'Annulé',
  'AVAILABLE': 'Disponible',
  'OCCUPIED': 'Occupée',
  'RESERVED': 'Réservée',
  'true': 'Oui',
  'false': 'Non',
};

const roleLabels = {
  'ADMIN': 'Administrateur',
  'MANAGER': 'Gérant',
  'CASHIER': 'Caissier',
  'WAITER': 'Serveur',
  'STOCK_KEEPER': 'Responsable stock',
  'SUPER_ADMIN': 'Super administrateur',
};

String label(Object? value) => value == null ? '' : _french['$value'] ?? '$value';
