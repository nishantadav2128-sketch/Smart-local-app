import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';

import '../../core/config/constants.dart';
import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/widgets/common.dart';

class SearchScreen extends ConsumerStatefulWidget {
  const SearchScreen({super.key});

  @override
  ConsumerState<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends ConsumerState<SearchScreen> {
  String? _category;
  double _radiusKm = AppConstants.defaultRadiusKm;
  double? _lat, _lng;
  List<ServiceListingDto> _results = [];
  bool _loading = false;
  bool _searched = false;
  bool _live = false;
  StreamSubscription<Position>? _posSub;
  String? _error;

  /// Keeps the receiver's blue dot moving in real time while results are shown.
  void _startLiveTracking() {
    if (_live) return;
    _live = true;
    _posSub = Geolocator.getPositionStream(
      locationSettings:
          const LocationSettings(accuracy: LocationAccuracy.high, distanceFilter: 5),
    ).listen((pos) {
      if (!mounted) return;
      setState(() {
        _lat = pos.latitude;
        _lng = pos.longitude;
      });
    });
  }

  @override
  void dispose() {
    _posSub?.cancel();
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
        ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text('GPS unavailable: $e')));
      }
    }
  }

  Future<bool> _ensureLocation() async {
    if (_lat != null && _lng != null) return true;
    await _useGps();
    return _lat != null && _lng != null;
  }

  Future<void> _search() async {
    if (_category == null) {
      ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Pick a category first')));
      return;
    }
    final located = await _ensureLocation();
    if (!located) {
      setState(() => _error =
          'Location is required to find providers within your radius. Enable GPS and try again.');
      return;
    }
    setState(() { _loading = true; _error = null; });
    try {
      final resp = await ref.read(apiClientProvider).get('/receiver/search',
          queryParameters: {
            'category': _category,
            if (_lat != null) 'lat': _lat,
            if (_lng != null) 'lng': _lng,
            'radiusKm': _radiusKm,
          });
      setState(() {
        _results = ((resp.data['items'] ?? []) as List)
            .map((e) => ServiceListingDto.fromJson(e as Map<String, dynamic>))
            .toList();
        _searched = true;
      });
      if (_results.isNotEmpty) _startLiveTracking();
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.all(12),
      children: [
        Wrap(
          spacing: 8,
          children: [
            for (final code in AppConstants.serviceCategories.keys)
              CategoryChip(
                code: code,
                selected: _category == code,
                onTap: () => setState(() => _category = code),
              ),
          ],
        ),
        const SizedBox(height: 8),
        Row(children: [
          const Text('Radius'),
          Expanded(
            child: Slider(
              value: _radiusKm,
              min: 1,
              max: 10,
              divisions: 9,
              label: '${_radiusKm.toStringAsFixed(0)} km',
              onChanged: (v) => setState(() => _radiusKm = v),
            ),
          ),
          OutlinedButton.icon(
            icon: const Icon(Icons.my_location, size: 18),
            label: Text(_lat == null ? 'GPS' : 'OK'),
            onPressed: _useGps,
          ),
          const SizedBox(width: 8),
          FilledButton(onPressed: _loading ? null : _search, child: const Text('Search')),
        ]),
        if (_lat != null && _results.isNotEmpty) ...[
          SizedBox(
            height: 180,
            child: FlutterMap(
              options: MapOptions(
                  initialCenter: LatLng(_lat!, _lng!), initialZoom: 14),
              children: [
                TileLayer(
                    urlTemplate:
                        'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                    userAgentPackageName: 'com.smartlocal.app'),
                MarkerLayer(markers: [
                  Marker(
                      point: LatLng(_lat!, _lng!),
                      width: 40,
                      height: 40,
                      child: const Icon(Icons.person_pin_circle,
                          color: Colors.blue, size: 36)),
                  for (final r in _results)
                    if (r.providerLat != null && r.providerLng != null)
                      Marker(
                          point: LatLng(r.providerLat!, r.providerLng!),
                          width: 40,
                          height: 40,
                          child: const Icon(Icons.location_on,
                              color: Colors.red)),
                ]),
              ],
            ),
          ),
          const SizedBox(height: 8),
        ],
        if (_loading) const Padding(
            padding: EdgeInsets.all(32), child: LoadingView()),
        if (_error != null) ErrorView(message: _error!, onRetry: _search),
        if (!_loading && _error == null && _results.isEmpty)
          EmptyView(
            message: _searched
                ? 'No providers found within ${_radiusKm.toStringAsFixed(0)} km.\nTry a larger radius.'
                : 'Pick a category and search to find\nproviders near you',
            icon: Icons.search,
          ),
        for (final r in _results)
          Card(
            margin: const EdgeInsets.symmetric(vertical: 4),
            child: ListTile(
              title: Text(r.title),
              subtitle: Text(
                  '${r.providerName} · ${priceLabel(r.price, r.priceUnit)}'
                  '${r.distanceKm != null ? ' · ${r.distanceKm!.toStringAsFixed(1)} km' : ''}'
                  '${r.ratingAvg != null ? ' · ★${r.ratingAvg}' : ''}'),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => Navigator.pushNamed(context, '/receiver/book',
                      arguments: {'listing': r.toJson()})
                  .then((_) => _search()),
            ),
          ),
      ],
    );
  }
}
