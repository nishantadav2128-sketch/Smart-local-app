import 'package:dio/dio.dart';

import 'api_exception.dart';

/// Maps Dio + backend ApiError payloads to friendly strings (lld.md §7.4).
String friendlyError(Object error) {
  if (error is ApiException) {
    switch (error.code) {
      case 'EMAIL_ALREADY_EXISTS':
        return 'This email is already registered. Try logging in.';
      case 'INVALID_CREDENTIALS':
        return 'Wrong email or password.';
      case 'ACCOUNT_SUSPENDED':
        return 'Your account is suspended. Contact support.';
      case 'ACCOUNT_BANNED':
        return 'Your account has been banned.';
      case 'OTP_INVALID':
        return 'That code is incorrect or already used.';
      case 'OTP_EXPIRED':
        return 'Code expired — request a new one.';
      case 'OTP_TOO_MANY_ATTEMPTS':
        return 'Too many wrong attempts. Request a new code.';
      case 'OTP_RESEND_COOLDOWN':
        return 'Please wait 60s before requesting a new code.';
      case 'LISTING_INACTIVE':
        return 'This service is no longer available.';
      case 'PROVIDER_OUT_OF_RADIUS':
        return 'The provider is outside your 3 km service area.';
      case 'ALREADY_RATED':
        return 'You already rated this booking.';
      case 'CANNOT_REPORT_SELF':
        return 'You cannot report yourself.';
      case 'VALIDATION_ERROR':
        return error.message;
      default:
        return error.message;
    }
  }
  if (error is DioException) {
    final resp = error.response;
    if (resp?.data is Map) {
      final data = resp?.data is Map ? resp!.data as Map : <String, dynamic>{'message': resp?.data?.toString() ?? 'Unknown error'};
      return (data['message'] ?? 'Request failed (${resp?.statusCode})').toString();
    }
    switch (error.type) {
      case DioExceptionType.connectionTimeout:
      case DioExceptionType.sendTimeout:
      case DioExceptionType.receiveTimeout:
        return 'Server timed out. Try again.';
      case DioExceptionType.connectionError:
        return 'Cannot reach the server. Check your connection / API_BASE_URL.';
      default:
        return 'Network error: ${error.message}';
    }
  }
  return 'Something went wrong. Please try again.';
}
