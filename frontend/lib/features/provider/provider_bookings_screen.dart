import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/constants.dart';
import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/widgets/common.dart';

class ProviderBookingsScreen extends ConsumerStatefulWidget {
  const ProviderBookingsScreen({super.key});

  @override
  ConsumerState<ProviderBookingsScreen> createState() =>
      _ProviderBookingsScreenState();
}

class _ProviderBookingsScreenState
    extends ConsumerState<ProviderBookingsScreen> {
  String _filter = '';
  List<BookingDto> _items = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final resp =
          await ref.read(apiClientProvider).get('/provider/bookings',
              queryParameters: _filter.isNotEmpty ? {'status': _filter} : null);
      setState(() => _items = ((resp.data['items'] ?? []) as List)
          .map((e) => BookingDto.fromJson(e as Map<String, dynamic>))
          .toList());
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _action(BookingDto b, String action, {String? reason}) async {
    try {
      await ref.read(apiClientProvider).post(
          '/provider/bookings/${b.id}/$action',
          data: reason != null ? {'reason': reason} : null);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  Future<void> _reject(BookingDto b) async {
    final controller = TextEditingController();
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Reject booking?'),
        content: TextField(
          controller: controller,
          decoration:
              const InputDecoration(labelText: 'Reason (optional)'),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Reject')),
        ],
      ),
    );
    if (ok == true) _action(b, 'reject', reason: controller.text.trim());
  }

  @override
  Widget build(BuildContext context) {
    return Column(children: [
      SizedBox(
        height: 52,
        child: ListView(
          scrollDirection: Axis.horizontal,
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
          children: [
            for (final s in ['', ...AppConstants.bookingStatuses])
              Padding(
                padding: const EdgeInsets.only(right: 8),
                child: ChoiceChip(
                  label: Text(s.isEmpty ? 'ALL' : s),
                  selected: _filter == s,
                  onSelected: (_) {
                    setState(() => _filter = s);
                    _load();
                  },
                ),
              ),
          ],
        ),
      ),
      Expanded(
        child: _loading
            ? const LoadingView()
            : _error != null
                ? ErrorView(message: _error!, onRetry: _load)
                : _items.isEmpty
                    ? const EmptyView(message: 'No bookings here yet')
                    : RefreshIndicator(
                        onRefresh: _load,
                        child: ListView(
                          padding: const EdgeInsets.all(12),
                          children: [
                            for (final b in _items)
                              Card(
                                child: ListTile(
                                  title: Text(b.listingTitle),
                                  subtitle: Text(
                                      '${b.receiverName} · ${b.status}\n${b.address}${b.receiverPhone != null && b.receiverPhone!.isNotEmpty ? '\nPhone: ${b.receiverPhone}' : ''}'),
                                  isThreeLine: true,
                                  trailing: _trailing(b),
                                ),
                              ),
                          ],
                        ),
                      ),
      ),
    ]);
  }

  Widget? _trailing(BookingDto b) {
    switch (b.status) {
      case 'PENDING':
        return Row(mainAxisSize: MainAxisSize.min, children: [
          IconButton(
              tooltip: 'Accept',
              icon: const Icon(Icons.check_circle_outline,
                  color: Colors.green),
              onPressed: () => _action(b, 'accept')),
          IconButton(
              tooltip: 'Reject',
              icon: const Icon(Icons.cancel_outlined, color: Colors.red),
              onPressed: () => _reject(b)),
        ]);
      case 'ACCEPTED':
        return FilledButton.tonal(
            onPressed: () => _action(b, 'complete'),
            child: const Text('Complete'));
      default:
        return Chip(label: Text(b.status));
    }
  }
}
