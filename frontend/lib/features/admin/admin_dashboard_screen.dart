import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/providers/session_provider.dart';
import '../../core/widgets/common.dart';

class AdminDashboardScreen extends ConsumerStatefulWidget {
  const AdminDashboardScreen({super.key});

  @override
  ConsumerState<AdminDashboardScreen> createState() =>
      _AdminDashboardScreenState();
}

class _AdminDashboardScreenState
    extends ConsumerState<AdminDashboardScreen> {
  Map<String, dynamic>? summary;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _error = null);
    try {
      final resp =
          await ref.read(apiClientProvider).get('/admin/analytics/summary');
      setState(() => summary = (resp.data as Map).cast<String, dynamic>());
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Admin Dashboard')),
      drawer: Drawer(
        child: ListView(children: [
          const DrawerHeader(
              child: Text('Smart Local Service — Admin',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold))),
          ListTile(
              leading: const Icon(Icons.people_outline),
              title: const Text('Users'),
              onTap: () => Navigator.pushNamed(context, '/admin/users')),
          ListTile(
              leading: const Icon(Icons.flag_outlined),
              title: const Text('Reports'),
              onTap: () => Navigator.pushNamed(context, '/admin/reports')),
          const Divider(),
          ListTile(
              leading: const Icon(Icons.logout),
              title: const Text('Log out'),
              onTap: () async {
                await ref.read(sessionProvider.notifier).logout();
                if (context.mounted) {
                  Navigator.pushNamedAndRemoveUntil(
                      context, '/welcome', (_) => false);
                }
              }),
        ]),
      ),
      body: _error != null
          ? ErrorView(message: _error!, onRetry: _load)
          : summary == null
              ? const LoadingView()
              : RefreshIndicator(
                  onRefresh: _load,
                  child: ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      GridView.count(
                        crossAxisCount: 2,
                        shrinkWrap: true,
                        physics: const NeverScrollableScrollPhysics(),
                        mainAxisSpacing: 12,
                        crossAxisSpacing: 12,
                        childAspectRatio: 1.6,
                        children: [
                          _statCard('Users', _totalUsers()),
                          _statCard('Providers', summary!['totalProviders']),
                          _statCard('Receivers', summary!['totalReceivers']),
                          _statCard('Listings', summary!['totalListings']),
                          _statCard('Bookings', summary!['totalBookings']),
                          _statCard('Completed', summary!['completedBookings']),
                          _statCard('Avg rating', _avgRating()),
                          _statCard('Open reports', summary!['openReports'],
                              highlight: true),
                        ],
                      ),
                    ],
                  ),
                ),
    );
  }

  dynamic _totalUsers() =>
      ((summary!['totalProviders'] ?? 0) as num) +
      ((summary!['totalReceivers'] ?? 0) as num);

  String _avgRating() {
    final v = summary!['avgRating'];
    return v == null ? '—' : (v as num).toStringAsFixed(1);
  }

  Widget _statCard(String label, dynamic value, {bool highlight = false}) {
    return Card(
      color: highlight ? Colors.orange.shade50 : null,
      child: Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text('${value ?? "—"}',
              style:
                  const TextStyle(fontSize: 28, fontWeight: FontWeight.bold)),
          Text(label),
        ]),
      ),
    );
  }
}
