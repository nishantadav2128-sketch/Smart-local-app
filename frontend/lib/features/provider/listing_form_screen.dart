import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/config/constants.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/utils/validators.dart';

class ListingFormScreen extends ConsumerStatefulWidget {
  final Map<String, dynamic>? existing;
  const ListingFormScreen({super.key, this.existing});

  @override
  ConsumerState<ListingFormScreen> createState() => _ListingFormScreenState();
}

class _ListingFormScreenState extends ConsumerState<ListingFormScreen> {
  final _formKey = GlobalKey<FormState>();
  final _title = TextEditingController();
  final _description = TextEditingController();
  final _price = TextEditingController();
  String? _category;
  String _priceUnit = 'PER_HOUR';
  bool _busy = false;

  @override
  void dispose() {
    _title.dispose();
    _description.dispose();
    _price.dispose();
    super.dispose();
  }

  @override
  void initState() {
    super.initState();
    final e = widget.existing;
    if (e != null) {
      _category = e['category'] as String?;
      _title.text = (e['title'] ?? '') as String;
      _description.text = (e['description'] ?? '') as String;
      _price.text = (e['price'] ?? '').toString();
      _priceUnit = (e['priceUnit'] ?? 'PER_HOUR') as String;
    }
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    if (_category == null) {
      ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Pick your service category')));
      return;
    }
    setState(() => _busy = true);
    try {
      final dio = ref.read(apiClientProvider);
      final body = {
        'category': _category,
        'title': _title.text.trim(),
        'description': _description.text.trim(),
        'price': num.tryParse(_price.text.trim()) ?? 0,
        'priceUnit': _priceUnit,
      };
      if (widget.existing != null) {
        await dio.put('/provider/listings/${widget.existing!['id']}', data: body);
      } else {
        await dio.post('/provider/listings', data: body);
      }
      if (mounted) Navigator.pop(context);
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
    return Scaffold(
      appBar: AppBar(
          title: Text(widget.existing != null ? 'Edit listing' : 'New listing')),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            DropdownButtonFormField<String>(
              initialValue: _category,
              decoration:
                  const InputDecoration(labelText: 'Service category'),
              items: AppConstants.serviceCategories.entries
                  .map((e) => DropdownMenuItem(value: e.key, child: Text(e.value)))
                  .toList(),
              onChanged: widget.existing != null
                  ? null // category fixed after creation (lld.md §3.4)
                  : (v) => setState(() => _category = v),
            ),
            const SizedBox(height: 12),
            TextFormField(
                controller: _title,
                decoration: const InputDecoration(labelText: 'Title'),
                validator: (v) => Validators.required(v, field: 'Title')),
            const SizedBox(height: 12),
            TextFormField(
                controller: _description,
                maxLines: 3,
                decoration:
                    const InputDecoration(labelText: 'Description'),
                validator: (v) =>
                    Validators.required(v, field: 'Description')),
            const SizedBox(height: 12),
            TextFormField(
                controller: _price,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Price (₹)'),
                validator: Validators.price),
            const SizedBox(height: 12),
            DropdownButtonFormField<String>(
              initialValue: _priceUnit,
              decoration: const InputDecoration(labelText: 'Price unit'),
              items: AppConstants.priceUnits.keys
                  .map((u) => DropdownMenuItem(value: u, child: Text(u)))
                  .toList(),
              onChanged: (v) => setState(() => _priceUnit = v!),
            ),
            const SizedBox(height: 20),
            FilledButton(
              onPressed: _busy ? null : _submit,
              child: _busy
                  ? const SizedBox(height: 20, width: 20,
                      child: CircularProgressIndicator(strokeWidth: 2))
                  : const Text('Save listing'),
            ),
          ],
        ),
      ),
    );
  }
}
