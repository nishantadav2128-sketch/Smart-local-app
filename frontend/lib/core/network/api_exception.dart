/// Typed API failure carrying the backend ErrorCode (lld.md §9.2).
class ApiException implements Exception {
  final String code;
  final String message;
  final int status;
  ApiException(this.code, this.message, this.status);

  @override
  String toString() => message;
}
