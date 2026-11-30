import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/widgets/common.dart';

class ProviderListingsScreen extends ConsumerStatefulWidget {
  const ProviderListingsScreen({super.key});

  @override
  ConsumerState<ProviderListingsScreen> createState() =>
      _ProviderListingsScreenState();
}

class _ProviderListingsScreenState
    extends ConsumerState<ProviderListingsScreen> {
  List<ServiceListingDto> _items = [];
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
      final resp = await ref.read(apiClientProvider).get('/provider/listings');
      setState(() => _items = ((resp.data['items'] ?? []) as List)
          .map((e) => ServiceListingDto.fromJson(e as Map<String, dynamic>))
          .toList());
    } on DioException catch (e) {
      setState(() => _error = friendlyError(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _delete(ServiceListingDto l) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (_) => AlertDialog(
        title: const Text('Remove listing?'),
        content: Text('"${l.title}" will be hidden from search.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Remove')),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ref.read(apiClientProvider).delete('/provider/listings/${l.id}');
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    }
  }

  void _openForm() {
    Navigator.pushNamed(context, '/provider/listing-form')
        .then((_) => _load());
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) return const LoadingView();
    if (_error != null) return ErrorView(message: _error!, onRetry: _load);
    if (_items.isEmpty) {
      return Scaffold(
        floatingActionButton: FloatingActionButton.extended(
          onPressed: _openForm,
          icon: const Icon(Icons.add),
          label: const Text('New listing'),
        ),
        body: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const EmptyView(
                icon: Icons.storefront,
                message: 'No listing yet. Create one to appear in searches.',
              ),
              const SizedBox(height: 12),
              FilledButton.icon(
                onPressed: _openForm,
                icon: const Icon(Icons.add),
                label: const Text('Create your first listing'),
              ),
            ],
          ),
        ),
      );
    }
    return Scaffold(
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _openForm,
        icon: const Icon(Icons.add),
        label: const Text('New listing'),
      ),
      body: RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(12),
        children: [
          for (final l in _items)
            Card(
              child: ListTile(
                title: Text(l.title),
                subtitle: Text(
                    '${l.category} · ${priceLabel(l.price, l.priceUnit)}'
                    '${l.active ? '' : ' · INACTIVE'}'),
                trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                  IconButton(
                      icon: const Icon(Icons.edit_outlined),
                      onPressed: () => Navigator.pushNamed(
                              context, '/provider/listing-form',
                              arguments: {'listing': l.toJson()})
                          .then((_) => _load())),
                  IconButton(
                      icon: const Icon(Icons.delete_outline),
                      onPressed: () => _delete(l)),
                ]),
              ),
              ),
        ],
      ),
      ),
    );
  }
}
