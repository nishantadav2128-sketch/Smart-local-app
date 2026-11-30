import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/providers/session_provider.dart';
import '../../core/widgets/common.dart';

class AdminUsersScreen extends ConsumerStatefulWidget {
  const AdminUsersScreen({super.key});

  @override
  ConsumerState<AdminUsersScreen> createState() => _AdminUsersScreenState();
}

class _AdminUsersScreenState extends ConsumerState<AdminUsersScreen> {
  String _role = '';
  String _status = '';
  List<Map<String, dynamic>> _items = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final resp = await ref.read(apiClientProvider).get('/admin/users',
          queryParameters: {
            if (_role.isNotEmpty) 'role': _role,
            if (_status.isNotEmpty) 'status': _status,
          });
      setState(() => _items = ((resp.data['items'] ?? []) as List)
          .map((e) => (e as Map).cast<String, dynamic>())
          .toList());
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _post(String path, {Map<String, dynamic>? body}) async {
    try {
      await ref.read(apiClientProvider).post(path, data: body);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  Future<void> _dismiss(Map<String, dynamic> u) async {
    final action = await showDialog<String>(
      context: context,
      builder: (_) => AlertDialog(
        title: Text('Dismiss ${u['name']}?'),
        content:
            const Text('SUSPEND hides their listings temporarily; BAN is permanent.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancel')),
          FilledButton.tonal(
              onPressed: () => Navigator.pop(context, 'SUSPEND'),
              child: const Text('Suspend')),
          FilledButton(
              onPressed: () => Navigator.pop(context, 'BAN'),
              child: const Text('Ban')),
        ],
      ),
    );
    if (action == null) return;
    _post('/admin/users/${u['id']}/dismiss', body: {'action': action});
  }

  @override
  Widget build(BuildContext context) {
    final currentUserId = ref.watch(sessionProvider).user?.id;
    return Scaffold(
      appBar: AppBar(title: const Text('Users')),
      body: Column(children: [
        Padding(
          padding: const EdgeInsets.all(8),
          child: Wrap(spacing: 8, children: [
            for (final r in ['', 'PROVIDER', 'RECEIVER'])
              ChoiceChip(
                  label: Text(r.isEmpty ? 'ALL' : r),
                  selected: _role == r,
                  onSelected: (_) { setState(() => _role = r); _load(); }),
            for (final s in ['', 'ACTIVE', 'PENDING', 'SUSPENDED', 'BANNED'])
              ChoiceChip(
                  label: Text(s.isEmpty ? 'ANY STATUS' : s),
                  selected: _status == s,
                  onSelected: (_) { setState(() => _status = s); _load(); }),
          ]),
        ),
        Expanded(
          child: _loading
              ? const LoadingView()
              : _error != null
                  ? ErrorView(message: _error!, onRetry: _load)
                  : ListView(
                      padding: const EdgeInsets.all(12),
                      children: [
                        for (final u in _items)
                          Card(
                            child: ListTile(
                              title: Text('${u['name']} (${u['role']})'),
                              subtitle: Text(
                                  '${u['email']}\n${u['category'] ?? ''} ${u['status']}'
                                  ' · listings ${u['listingsCount'] ?? 0}'
                                  ' · ★${u['ratingAvg'] ?? '-'}'),
                              isThreeLine: true,
                              trailing: u['id'] == currentUserId
                                  ? null
                                  : u['status'] == 'ACTIVE'
                                      ? IconButton(
                                          icon: const Icon(Icons.block),
                                          tooltip: 'Dismiss',
                                          onPressed: () => _dismiss(u))
                                      : IconButton(
                                          icon: const Icon(Icons.restore),
                                          tooltip: 'Reinstate',
                                          onPressed: () =>
                                              _post('/admin/users/${u['id']}/reinstate')),
                            ),
                          ),
                      ],
                    ),
        ),
      ]),
    );
  }
}
