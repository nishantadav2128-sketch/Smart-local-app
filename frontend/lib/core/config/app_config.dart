/// Compile-time config via --dart-define (lld.md §10.3).
///
/// Emulator:   flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api
/// Device:     flutter run --dart-define=API_BASE_URL=`http://<LAN-IP>:8080/api`
class AppConfig {
  static const apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://10.0.2.2:8080/api',
  );

  static const useGoogleMaps =
      bool.fromEnvironment('USE_GOOGLE_MAPS', defaultValue: false);
  static const googleMapsKey = String.fromEnvironment('GOOGLE_MAPS_KEY');

  /// Photos are served from the server root (/uploads/**), not under /api.
  static String get serverBaseUrl => apiBaseUrl.replaceAll('/api', '');

  static Uri resolvePhoto(String? photoPath) {
    if (photoPath == null || photoPath.isEmpty) {
      return Uri.parse('$serverBaseUrl/uploads/placeholder.png');
    }
    return Uri.parse('$serverBaseUrl$photoPath');
  }
}
