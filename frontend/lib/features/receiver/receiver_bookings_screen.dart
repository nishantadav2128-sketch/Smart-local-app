import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/constants.dart';
import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/widgets/common.dart';

class ReceiverBookingsScreen extends ConsumerStatefulWidget {
  const ReceiverBookingsScreen({super.key});

  @override
  ConsumerState<ReceiverBookingsScreen> createState() =>
      _ReceiverBookingsScreenState();
}

class _ReceiverBookingsScreenState
    extends ConsumerState<ReceiverBookingsScreen> {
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
          await ref.read(apiClientProvider).get('/receiver/bookings',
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

  Future<void> _cancel(BookingDto b) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Cancel booking?'),
        content: Text('"${b.listingTitle}" will be cancelled.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Keep')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Cancel booking')),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ref
          .read(apiClientProvider)
          .post('/receiver/bookings/${b.id}/cancel');
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  Future<void> _rate(BookingDto b) async {
    int stars = 5;
    final comment = TextEditingController();
    final ok = await showModalBottomSheet<bool>(
      context: context,
      builder: (_) => StatefulBuilder(
        builder: (context, setSheet) => Padding(
          padding: EdgeInsets.only(
              left: 20, right: 20, top: 20,
              bottom: MediaQuery.of(context).viewInsets.bottom + 20),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            const Text('Rate this service',
                style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
            const SizedBox(height: 8),
            StarRating(
              value: stars.toDouble(),
              onChanged: (v) => setSheet(() => stars = v),
              size: 36,
            ),
            TextField(
                controller: comment,
                decoration:
                    const InputDecoration(labelText: 'Comment (optional)')),
            const SizedBox(height: 12),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Submit rating'),
            ),
          ]),
        ),
      ),
    );
    if (ok != true) return;
    try {
      await ref.read(apiClientProvider).post('/receiver/bookings/${b.id}/rating',
          data: {'stars': stars, 'comment': comment.text.trim()});
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('Thanks for rating!')));
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  Future<void> _report(BookingDto b) async {
    final reason = TextEditingController();
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: Text('Report ${b.providerName}?'),
        content: TextField(
            controller: reason,
            maxLines: 3,
            decoration: const InputDecoration(labelText: 'Why?')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Send report')),
        ],
      ),
    );
    if (ok != true || reason.text.trim().isEmpty) return;
    try {
      await ref.read(apiClientProvider).post('/reports', data: {
        'targetUserId': b.providerId,
        'reason': reason.text.trim(),
      });
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('Report sent to admins')));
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
                    ? const EmptyView(message: 'No bookings yet — search a service!')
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
                                      '${b.providerName} · ${b.status}\n${b.address}'),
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
        return OutlinedButton(
            onPressed: () => _cancel(b), child: const Text('Cancel'));
      case 'COMPLETED':
        return Row(mainAxisSize: MainAxisSize.min, children: [
          IconButton(
              tooltip: 'Rate',
              icon: const Icon(Icons.star_outline, color: Colors.amber),
              onPressed: () => _rate(b)),
          IconButton(
              tooltip: 'Report provider',
              icon: const Icon(Icons.flag_outlined),
              onPressed: () => _report(b)),
        ]);
      default:
        return Chip(label: Text(b.status));
    }
  }
}
