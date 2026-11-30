import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/widgets/common.dart';

class AdminReportsScreen extends ConsumerStatefulWidget {
  const AdminReportsScreen({super.key});

  @override
  ConsumerState<AdminReportsScreen> createState() =>
      _AdminReportsScreenState();
}

class _AdminReportsScreenState extends ConsumerState<AdminReportsScreen> {
  List<Map<String, dynamic>> _items = [];
  bool _loading = true;
  String? _error;
  String _statusFilter = 'OPEN';

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final resp = await ref
          .read(apiClientProvider)
          .get('/admin/reports', queryParameters: {'status': _statusFilter});
      setState(() => _items = ((resp.data['items'] ?? []) as List)
          .map((e) => (e as Map).cast<String, dynamic>())
          .toList());
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _resolve(Map<String, dynamic> r) async {
    final outcome = await showDialog<String>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Resolve report'),
        content: const Text(
            'NO_ACTION closes the report. DISMISS_USER suspends the reported '
            'user and hides their listings.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancel')),
          FilledButton.tonal(
              onPressed: () => Navigator.pop(context, 'NO_ACTION'),
              child: const Text('No action')),
          FilledButton(
              onPressed: () => Navigator.pop(context, 'DISMISS_USER'),
              child: const Text('Dismiss user')),
        ],
      ),
    );
    if (outcome == null) return;
    try {
      await ref.read(apiClientProvider).post('/admin/reports/${r['id']}/resolve',
          data: {'action': outcome});
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Reports')),
      body: Column(children: [
        Padding(
          padding: const EdgeInsets.all(8),
          child: Wrap(spacing: 8, children: [
            for (final s in ['OPEN', 'RESOLVED', 'DISMISSED'])
              ChoiceChip(
                  label: Text(s),
                  selected: _statusFilter == s,
                  onSelected: (_) { setState(() => _statusFilter = s); _load(); }),
          ]),
        ),
        Expanded(
          child: _loading
              ? const LoadingView()
              : _error != null
                  ? ErrorView(message: _error!, onRetry: _load)
                  : _items.isEmpty
                      ? const EmptyView(message: 'No reports', icon: Icons.verified_outlined)
                      : RefreshIndicator(
                          onRefresh: _load,
                          child: ListView(
                            padding: const EdgeInsets.all(12),
                            children: [
                              for (final r in _items)
                                Card(
                                  child: ListTile(
                                    title: Text(r['reason'] ?? ''),
                                    subtitle: Text(
                                        'By: ${r['reporterName'] ?? 'Unknown'} → ${r['targetUserName'] ?? 'User #${r['targetUserId']}'} (${r['targetUserRole'] ?? ''})'
                                        '\nStatus: ${r['status'] ?? ''}'
                                        '${r['resolutionNote'] != null ? '\nNote: ${r['resolutionNote']}' : ''}'
                                        '\n${r['createdAt'] ?? ''}'),
                                    isThreeLine: true,
                                    trailing: r['status'] == 'OPEN'
                                        ? FilledButton.tonal(
                                            onPressed: () => _resolve(r),
                                            child: const Text('Resolve'))
                                        : null,
                                  ),
                                ),
                            ],
                          ),
                        ),
        ),
      ]),
    );
  }
}
