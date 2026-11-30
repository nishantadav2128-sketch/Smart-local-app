import 'package:flutter/material.dart';

class AboutUsScreen extends StatelessWidget {
  const AboutUsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('About Us')),
      body: ListView(
        padding: const EdgeInsets.all(24),
        children: [
          const Icon(Icons.handyman_rounded, size: 72),
          const SizedBox(height: 16),
          const Text(
            'Smart Local Service Application',
            style: TextStyle(fontSize: 22, fontWeight: FontWeight.bold),
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 16),
          const Text(
            'We connect households with verified local service providers — '
            'electricians, mechanics, plumbers, LPG gas technicians, maids and '
            'grooming professionals — within a 3 km radius.\n\n'
            '• Providers publish one listing in their chosen category\n'
            '• Receivers search nearby, book instantly and pay on completion\n'
            '• Every completed job can be rated 1–5 stars\n'
            '• Reports are reviewed by admins to keep the community safe',
            style: TextStyle(height: 1.5),
          ),
        ],
      ),
    );
  }
}
