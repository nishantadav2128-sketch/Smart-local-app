import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/providers/session_provider.dart';

class AuthRepository {
  final Ref ref;
  AuthRepository(this.ref);

  Dio get _dio => ref.read(apiClientProvider);

  Future<void> register({
    required String name,
    required String email,
    required String password,
    required String role,
    String? category,
    double? latitude,
    double? longitude,
    String? address,
  }) async {
    final data = <String, dynamic>{
      'name': name,
      'email': email,
      'password': password,
      'role': role,
    };
    if (category != null) data['category'] = category;
    if (latitude != null) data['latitude'] = latitude;
    if (longitude != null) data['longitude'] = longitude;
    if (address != null && address.isNotEmpty) data['address'] = address;
    await _dio.post('/auth/register', data: data);
  }

  /// Backend returns 200 with an EMPTY body on success.
  Future<void> verifyOtp(String email, String otp, String purpose) async {
    await _dio.post('/auth/verify-otp',
        data: {'email': email, 'otp': otp, 'purpose': purpose});
  }

  Future<String> resendOtp(String email, String purpose) async {
    final resp = await _dio.post('/auth/resend-otp',
        data: {'email': email, 'purpose': purpose});
    if (resp.data['message'] != null) {
      return resp.data['message'].toString();
    }
    return 'Code sent';
  }

  Future<void> login(String email, String password) async {
    final resp = await _dio
        .post('/auth/login', data: {'email': email, 'password': password});
    final token = resp.data['token'] as String?;
    final userMap = resp.data['user'] as Map<String, dynamic>?;
    final user = userMap != null ? ApiUser.fromJson(userMap) : null;
    await ref.read(sessionProvider.notifier).onLogin(token, user);
  }

  Future<void> forgotPassword(String email) async {
    await _dio.post('/auth/forgot-password', data: {'email': email});
  }

  Future<void> resetPassword(
      String email, String otp, String newPassword) async {
    await _dio.post('/auth/reset-password', data: {
      'email': email,
      'otp': otp,
      'newPassword': newPassword,
    });
  }
}

final authRepositoryProvider =
    Provider<AuthRepository>((ref) => AuthRepository(ref));
