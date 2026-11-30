import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/models.dart';
import '../../core/providers/session_provider.dart';
import '../admin/admin_dashboard_screen.dart';
import '../profile/profile_screen.dart';
import '../provider/provider_bookings_screen.dart';
import '../provider/provider_listings_screen.dart';
import '../receiver/receiver_bookings_screen.dart';
import '../receiver/search_screen.dart';

/// Role-aware navigation shell (lld.md §7.3).
class HomeShell extends ConsumerStatefulWidget {
  const HomeShell({super.key});

  @override
  ConsumerState<HomeShell> createState() => _HomeShellState();
}

class _HomeShellState extends ConsumerState<HomeShell> {
  int _selectedIndex = 0;

  @override
  Widget build(BuildContext context) {
    final user = ref.watch(sessionProvider).user;
    final role = user?.role ?? UserRole.receiver;

    if (role == UserRole.admin) {
      return const AdminDashboardScreen();
    }

    final destinations = <_Dest>[
      if (role == UserRole.provider) ...[
        _Dest('My Listings', Icons.storefront, const ProviderListingsScreen()),
        _Dest('Bookings', Icons.receipt_long, const ProviderBookingsScreen()),
      ] else ...[
        _Dest('Search', Icons.search, const SearchScreen()),
        _Dest('My Bookings', Icons.receipt_long, const ReceiverBookingsScreen()),
      ],
      _Dest('Profile', Icons.person_outline, const ProfileScreen()),
    ];

    return DefaultTabController(
      length: destinations.length,
      child: Scaffold(
        drawer: _AppDrawer(role: role),
        appBar: AppBar(
          title: Text('Smart Local Service'),
          actions: [
            IconButton(
              icon: const Icon(Icons.info_outline),
              onPressed: () => Navigator.pushNamed(context, '/about'),
            ),
          ],
        ),
        body: TabBarView(
          children: destinations.map((d) => d.screen).toList(),
        ),
        bottomNavigationBar: Builder(builder: (navContext) {
          return NavigationBar(
            selectedIndex: _selectedIndex,
            onDestinationSelected: (i) {
              setState(() => _selectedIndex = i);
              DefaultTabController.of(navContext).animateTo(i);
            },
            destinations: destinations
                .map((d) => NavigationDestination(
                    icon: Icon(d.icon), label: d.label))
                .toList(),
          );
        }),
      ),
    );
  }
}

class _Dest {
  final String label;
  final IconData icon;
  final Widget screen;
  const _Dest(this.label, this.icon, this.screen);
}

class _AppDrawer extends ConsumerWidget {
  final String role;
  const _AppDrawer({required this.role});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Drawer(
      child: ListView(children: [
        DrawerHeader(
          decoration:
              BoxDecoration(color: Theme.of(context).colorScheme.primaryContainer),
          child: const Text('Smart Local Service',
              style: TextStyle(fontSize: 22, fontWeight: FontWeight.bold)),
        ),
        ListTile(
          leading: const Icon(Icons.person_outline),
          title: const Text('Profile'),
          onTap: () {
            Navigator.pop(context);
            Navigator.pushNamed(context, '/profile');
          },
        ),
        if (role == UserRole.admin)
          ListTile(
            leading: const Icon(Icons.admin_panel_settings_outlined),
            title: const Text('Users & Reports'),
            onTap: () {
              Navigator.pop(context);
              Navigator.pushNamed(context, '/admin/users');
            },
          ),
        ListTile(
          leading: const Icon(Icons.info_outline),
          title: const Text('About Us'),
          onTap: () {
            Navigator.pop(context);
            Navigator.pushNamed(context, '/about');
          },
        ),
        ListTile(
          leading: const Icon(Icons.contact_mail_outlined),
          title: const Text('Contact Us'),
          onTap: () {
            Navigator.pop(context);
            Navigator.pushNamed(context, '/contact');
          },
        ),
        const Divider(),
        ListTile(
          leading: const Icon(Icons.logout),
          title: const Text('Log out'),
          onTap: () async {
            await ref.read(sessionProvider.notifier).logout();
            if (context.mounted) {
              Navigator.pushNamedAndRemoveUntil(context, '/welcome', (_) => false);
            }
          },
        ),
      ]),
    );
  }
}
