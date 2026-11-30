import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../models/models.dart';
import '../network/api_client.dart';
import '../storage/token_store.dart';

class SessionState {
  final bool ready;      // restore() finished
  final bool authed;
  final ApiUser? user;

  const SessionState({this.ready = false, this.authed = false, this.user});

  SessionState copyWith({bool? ready, bool? authed, ApiUser? user}) =>
      SessionState(ready: ready ?? this.ready,
          authed: authed ?? this.authed, user: user ?? this.user);
}

class SessionController extends StateNotifier<SessionState> {
  final Ref ref;
  SessionController(this.ref) : super(const SessionState());

  Future<void> restore() async {
    final token = await ref.read(tokenStoreProvider).read();
    if (token == null || token.isEmpty) {
      state = const SessionState(ready: true);
      return;
    }
    try {
      final resp = await ref.read(apiClientProvider).get('/profile');
      state = SessionState(
          ready: true,
          authed: true,
          user: ApiUser.fromJson(resp.data as Map<String, dynamic>));
    } on DioException catch (e) {
      if (e.response?.statusCode == 401) {
        await logout();
      } else {
        // Offline - keep token but don't mark as fully authed
        state = const SessionState(ready: true, authed: false);
      }
    } catch (_) {
      state = const SessionState(ready: true, authed: false);
    }
  }

  Future<void> onLogin(String? token, ApiUser? user) async {
    if (token != null) {
      await ref.read(tokenStoreProvider).write(token);
    }
    state = SessionState(ready: true, authed: true, user: user);
  }

  Future<void> logout() async {
    await ref.read(tokenStoreProvider).clear();
    state = SessionState(ready: true);
  }
}

final sessionProvider =
    StateNotifierProvider<SessionController, SessionState>((ref) => SessionController(ref));
