import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';

import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/utils/validators.dart';

class BookingCreateScreen extends ConsumerStatefulWidget {
  final Map<String, dynamic> listing;
  const BookingCreateScreen({super.key, required this.listing});

  @override
  ConsumerState<BookingCreateScreen> createState() =>
      _BookingCreateScreenState();
}

class _BookingCreateScreenState extends ConsumerState<BookingCreateScreen> {
  final _address = TextEditingController();
  final _description = TextEditingController();
  final _phone = TextEditingController();
  double? _lat, _lng;
  bool _busy = false;

  @override
  void dispose() {
    _address.dispose();
    _description.dispose();
    _phone.dispose();
    super.dispose();
  }

  Future<void> _useGps() async {
    try {
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        throw Exception('permission denied');
      }
      final pos = await Geolocator.getCurrentPosition(
          locationSettings:
              const LocationSettings(accuracy: LocationAccuracy.high));
      setState(() {
        _lat = pos.latitude;
        _lng = pos.longitude;
      });
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('GPS unavailable: $e')));
      }
    }
  }

  Future<void> _submit() async {
    if (_lat == null) {
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
          content: Text('Share your GPS location so the provider can find you')));
      return;
    }
    final addrErr = Validators.required(_address.text, field: 'Address');
    if (addrErr != null) {
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(addrErr)));
      return;
    }
    setState(() => _busy = true);
    try {
      await ref.read(apiClientProvider).post('/receiver/bookings', data: {
        'listingId': widget.listing['id'],
        'latitude': _lat,
        'longitude': _lng,
        'address': _address.text.trim(),
        'description': _description.text.trim(),
        if (_phone.text.trim().isNotEmpty) 'phone': _phone.text.trim(),
      });
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Booking requested!')));
      Navigator.pop(context);
    } on DioException catch (e) {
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
    final l = widget.listing;
    return Scaffold(
      appBar: AppBar(title: Text(l['title'] ?? 'Book service')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Card(child: ListTile(
            title: Text('${l['providerName'] ?? ''}'),
            subtitle: Text(l['description'] ?? ''),
            trailing: Text(l['price'] != null ? 'â‚¹${l['price']}' : ''),
          )),
          const SizedBox(height: 16),
          OutlinedButton.icon(
            icon: Icon(_lat == null ? Icons.my_location : Icons.check_circle,
                color: _lat == null ? null : Colors.green),
            label: Text(_lat == null
                ? 'Share my GPS location'
                : 'Location shared (${_lat!.toStringAsFixed(4)}, ${_lng!.toStringAsFixed(4)})'),
            onPressed: _useGps,
          ),
          const SizedBox(height: 12),
          TextFormField(
              controller: _address,
              decoration:
                  const InputDecoration(labelText: 'Exact address'),
              validator: (v) => Validators.required(v, field: 'Address')),
          const SizedBox(height: 12),
          TextFormField(
              controller: _phone,
              keyboardType: TextInputType.phone,
              decoration:
                  const InputDecoration(labelText: 'Phone number')),
          const SizedBox(height: 12),
          TextFormField(
              controller: _description,
              maxLines: 3,
              decoration: const InputDecoration(
                  labelText: 'What do you need done?')),
          const SizedBox(height: 20),
          FilledButton(
            onPressed: _busy ? null : _submit,
            child: _busy
                ? const SizedBox(height: 20, width: 20,
                    child: CircularProgressIndicator(strokeWidth: 2))
                : const Text('Request booking'),
          ),
        ],
      ),
    );
  }
}
