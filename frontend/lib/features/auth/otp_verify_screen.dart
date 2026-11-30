import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/models.dart';
import '../../core/network/error_mapper.dart';
import '../../core/utils/validators.dart';
import 'auth_repository.dart';

class OtpVerifyScreen extends ConsumerStatefulWidget {
  final String email;
  final String purpose;
  final bool fromSignup;
  const OtpVerifyScreen({
    super.key,
    required this.email,
    required this.purpose,
    this.fromSignup = true,
  });

  @override
  ConsumerState<OtpVerifyScreen> createState() => _OtpVerifyScreenState();
}

class _OtpVerifyScreenState extends ConsumerState<OtpVerifyScreen> {
  final _otp = TextEditingController();
  bool _busy = false;

  @override
  void dispose() {
    _otp.dispose();
    super.dispose();
  }

  Future<void> _verify() async {
    final err = Validators.otp(_otp.text);
    if (err != null) {
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(err)));
      return;
    }
    setState(() => _busy = true);
    try {
      // Always verify OTP via backend first (for both register and password reset)
      await ref.read(authRepositoryProvider).verifyOtp(
          widget.email, _otp.text.trim(), widget.purpose);
      if (!mounted) return;
      if (widget.purpose == OtpPurpose.passwordReset) {
        Navigator.pushReplacementNamed(context, '/reset', arguments: {
          'email': widget.email,
          'otp': _otp.text.trim(),
        });
      } else {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
            content: Text('Email verified! Please log in.')));
        Navigator.pushNamedAndRemoveUntil(context, '/login', (_) => false);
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

  Future<void> _resend() async {
    try {
      final msg = await ref
          .read(authRepositoryProvider)
          .resendOtp(widget.email, widget.purpose);
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(msg)));
      }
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
      appBar: AppBar(title: const Text('Verify email')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text('Enter the 6-digit code sent to ${widget.email}',
              style: Theme.of(context).textTheme.bodyLarge),
          const SizedBox(height: 20),
          TextField(
            controller: _otp,
            keyboardType: TextInputType.number,
            maxLength: 6,
            textAlign: TextAlign.center,
            style: const TextStyle(fontSize: 28, letterSpacing: 12),
            decoration:
                const InputDecoration(counterText: '', hintText: '••••••'),
          ),
          const SizedBox(height: 16),
          FilledButton(
            onPressed: _busy ? null : _verify,
            child: _busy
                ? const SizedBox(height: 20, width: 20,
                    child: CircularProgressIndicator(strokeWidth: 2))
                : Text(widget.purpose == OtpPurpose.register
                    ? 'Verify & continue'
                    : 'Continue'),
          ),
          TextButton(onPressed: _resend, child: const Text('Resend code')),
        ],
      ),
    );
  }
}
