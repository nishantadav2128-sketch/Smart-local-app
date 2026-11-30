import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/config/app_config.dart';
import 'core/providers/session_provider.dart';
import 'core/theme/app_theme.dart';
import 'features/admin/admin_dashboard_screen.dart';
import 'features/admin/admin_reports_screen.dart';
import 'features/admin/admin_users_screen.dart';
import 'features/auth/forgot_password_screen.dart';
import 'features/auth/login_screen.dart';
import 'features/auth/otp_verify_screen.dart';
import 'features/auth/reset_password_screen.dart';
import 'features/auth/signup_screen.dart';
import 'features/auth/welcome_screen.dart';
import 'features/home/home_shell.dart';
import 'features/misc/about_us_screen.dart';
import 'features/misc/contact_us_screen.dart';
import 'features/profile/profile_screen.dart';
import 'features/provider/listing_form_screen.dart';
import 'features/provider/provider_bookings_screen.dart';
import 'features/provider/provider_listings_screen.dart';
import 'features/receiver/booking_create_screen.dart';
import 'features/receiver/receiver_bookings_screen.dart';
import 'features/receiver/search_screen.dart';

class SmartLocalApp extends ConsumerStatefulWidget {
  const SmartLocalApp({super.key});

  @override
  ConsumerState<SmartLocalApp> createState() => _SmartLocalAppState();
}

class _SmartLocalAppState extends ConsumerState<SmartLocalApp> {
  @override
  void initState() {
    super.initState();
    Future.microtask(
        () => ref.read(sessionProvider.notifier).restore());
  }

  @override
  Widget build(BuildContext context) {
    final session = ref.watch(sessionProvider);
    return MaterialApp(
      title: 'Smart Local Service',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light(),
      darkTheme: AppTheme.dark(),
      themeMode: ThemeMode.system,
      home: !session.ready
          ? const Scaffold(body: Center(child: CircularProgressIndicator()))
          : session.authed
              ? const HomeShell()
              : const WelcomeScreen(),
      routes: {
        '/welcome': (_) => const WelcomeScreen(),
        '/login': (_) => const LoginScreen(),
        '/signup': (_) => const SignupScreen(),
        '/forgot': (_) => const ForgotPasswordScreen(),
        '/reset': (_) => const ResetPasswordScreen(),
        '/home': (_) => const HomeShell(),
        '/profile': (_) => const ProfileScreen(),
        '/about': (_) => const AboutUsScreen(),
        '/contact': (_) => const ContactUsScreen(),
        '/provider/listings': (_) => const ProviderListingsScreen(),
        '/provider/bookings': (_) => const ProviderBookingsScreen(),
        '/receiver/search': (_) => const SearchScreen(),
        '/receiver/bookings': (_) => const ReceiverBookingsScreen(),
        '/admin/dashboard': (_) => const AdminDashboardScreen(),
        '/admin/users': (_) => const AdminUsersScreen(),
        '/admin/reports': (_) => const AdminReportsScreen(),
      },
      onGenerateRoute: (settings) {
        switch (settings.name) {
          case '/otp':
            final args = settings.arguments as Map<String, dynamic>?;
            return MaterialPageRoute(
              builder: (_) => OtpVerifyScreen(
                email: args?['email'] as String,
                purpose: args?['purpose'] as String,
                fromSignup: args?['fromSignup'] as bool? ?? true,
              ),
            );
          case '/receiver/book':
            final args = settings.arguments as Map<String, dynamic>?;
            return MaterialPageRoute(
              builder: (_) => BookingCreateScreen(listing: args?['listing']),
            );
          case '/provider/listing-form':
            final args = settings.arguments as Map<String, dynamic>?;
            return MaterialPageRoute(
              builder: (_) =>
                  ListingFormScreen(existing: args?['listing']),
            );
        }
        return null;
      },
    );
  }
}

/// Exposed for main.dart.
const kAppTitle = 'Smart Local Service';
final apiBaseForLogs = AppConfig.apiBaseUrl;
