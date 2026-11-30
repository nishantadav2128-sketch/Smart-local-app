import 'package:flutter/material.dart';

class ContactUsScreen extends StatelessWidget {
  const ContactUsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Contact Us')),
      body: ListView(
        padding: const EdgeInsets.all(24),
        children: const [
          ListTile(
              leading: Icon(Icons.email_outlined),
              title: Text('support@smartlocal.app')),
          ListTile(
              leading: Icon(Icons.phone_outlined),
              title: Text('+91 80000 00000')),
        ],
      ),
    );
  }
}
