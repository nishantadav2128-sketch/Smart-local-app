import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';

import '../../core/config/constants.dart';
import '../../core/models/models.dart';
import '../../core/network/error_mapper.dart';
import '../../core/utils/validators.dart';
import 'auth_repository.dart';

class SignupScreen extends ConsumerStatefulWidget {
  const SignupScreen({super.key});

  @override
  ConsumerState<SignupScreen> createState() => _SignupScreenState();
}

class _SignupScreenState extends ConsumerState<SignupScreen> {
  final _formKey = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _email = TextEditingController();
  final _password = TextEditingController();
  final _address = TextEditingController();
  String _role = UserRole.receiver;
  String? _category;
  double? _lat, _lng;
  bool _busy = false;
  String? _locError;

  @override
  void dispose() {
    _name.dispose();
    _email.dispose();
    _password.dispose();
    _address.dispose();
    super.dispose();
  }

  Future<void> _useGps() async {
    setState(() => _locError = null);
    try {
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        throw Exception('Location permission denied');
      }
      final pos = await Geolocator.getCurrentPosition(
          locationSettings:
              const LocationSettings(accuracy: LocationAccuracy.high));
      setState(() {
        _lat = pos.latitude;
        _lng = pos.longitude;
      });
    } catch (e) {
      setState(() => _locError = 'GPS failed: $e — you can type the address instead.');
    }
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    if (_role == UserRole.provider && _category == null) {
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
          content: Text('Providers must pick a service category')));
      return;
    }
    setState(() => _busy = true);
    try {
      await ref.read(authRepositoryProvider).register(
            name: _name.text.trim(),
            email: _email.text.trim(),
            password: _password.text,
            role: _role,
            category: _role == UserRole.provider ? _category : null,
            latitude: _lat,
            longitude: _lng,
            address: _address.text.trim(),
          );
      if (mounted) {
        Navigator.pushNamed(context, '/otp', arguments: {
          'email': _email.text.trim(),
          'purpose': OtpPurpose.register,
          'fromSignup': true,
        });
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Create account')),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            SegmentedButton<String>(
              segments: const [
                ButtonSegment(value: UserRole.receiver, label: Text('I need services')),
                ButtonSegment(value: UserRole.provider, label: Text('I provide services')),
              ],
              selected: {_role},
              onSelectionChanged: (s) => setState(() => _role = s.first),
            ),
            const SizedBox(height: 16),
            TextFormField(
                controller: _name,
                decoration: const InputDecoration(labelText: 'Full name'),
                validator: (v) => Validators.required(v, field: 'Name')),
            const SizedBox(height: 12),
            TextFormField(
                controller: _email,
                keyboardType: TextInputType.emailAddress,
                decoration: const InputDecoration(labelText: 'Email'),
                validator: Validators.email),
            const SizedBox(height: 12),
            TextFormField(
                controller: _password,
                obscureText: true,
                decoration: const InputDecoration(labelText: 'Password'),
                validator: Validators.password),
            if (_role == UserRole.provider) ...[
              const SizedBox(height: 12),
              DropdownButtonFormField<String>(
                initialValue: _category,
                decoration: const InputDecoration(
                    labelText: 'Service category (pick one)'),
                items: AppConstants.serviceCategories.entries
                    .map((e) => DropdownMenuItem(
                        value: e.key, child: Text(e.value)))
                    .toList(),
                onChanged: (v) => setState(() => _category = v),
                validator: (v) =>
                    v == null ? 'Choose your category' : null,
              ),
            ],
            const SizedBox(height: 12),
            TextFormField(
                controller: _address,
                decoration:
                    const InputDecoration(labelText: 'Address / area'),
                validator: (v) => Validators.required(v, field: 'Address')),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(
                child: OutlinedButton.icon(
                  icon: const Icon(Icons.my_location),
                  label: Text(_lat == null
                      ? 'Use my GPS location'
                      : 'GPS: ${_lat!.toStringAsFixed(4)}, ${_lng!.toStringAsFixed(4)}'),
                  onPressed: _useGps,
                ),
              ),
            ]),
            if (_locError != null)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Text(_locError!,
                    style: const TextStyle(color: Colors.orange)),
              ),
            const SizedBox(height: 20),
            FilledButton(
              onPressed: _busy ? null : _submit,
              child: _busy
                  ? const SizedBox(height: 20, width: 20,
                      child: CircularProgressIndicator(strokeWidth: 2))
                  : const Text('Sign up & verify email'),
            ),
          ],
        ),
      ),
    );
  }
}
