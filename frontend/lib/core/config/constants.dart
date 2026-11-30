/// App-wide constants (lld.md §7.5).
class AppConstants {
  static const double defaultRadiusKm = 3.0;
  static const double maxRadiusKm = 50.0;
  static const int otpLength = 6;

  static const serviceCategories = {
    'ELECTRICIAN': 'Electrician',
    'MECHANIC': 'Mechanic',
    'PLUMBER': 'Plumber',
    'LPG_GAS': 'LPG Gas',
    'MAID': 'Maid',
    'GROOMING': 'Grooming',
  };

  static const priceUnits = {
    'PER_HOUR': '/ hour',
    'PER_VISIT': '/ visit',
    'PER_DAY': '/ day',
    'FIXED': 'fixed',
  };

  static const bookingStatuses = [
    'PENDING', 'ACCEPTED', 'COMPLETED', 'CANCELLED', 'REJECTED'
  ];
}
