import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:image_picker/image_picker.dart';

import '../../core/config/app_config.dart';
import '../../core/models/models.dart';
import '../../core/network/api_client.dart';
import '../../core/network/error_mapper.dart';
import '../../core/providers/session_provider.dart';
import '../../core/storage/token_store.dart';
import '../../core/widgets/common.dart';

class ProfileScreen extends ConsumerStatefulWidget {
  const ProfileScreen({super.key});

  @override
  ConsumerState<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends ConsumerState<ProfileScreen> {
  final _name = TextEditingController();
  final _phone = TextEditingController();
  final _bio = TextEditingController();
  final _address = TextEditingController();
  bool _busy = false;
  bool _editing = false;
  bool _loading = true;
  String? _error;
  ApiUser? user;

  @override
  void dispose() {
    _name.dispose();
    _phone.dispose();
    _bio.dispose();
    _address.dispose();
    super.dispose();
  }

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final resp = await ref.read(apiClientProvider).get('/profile');
      final u = ApiUser.fromJson(resp.data as Map<String, dynamic>);
      setState(() {
        user = u;
        _name.text = u.name;
        _phone.text = u.phone ?? '';
        _bio.text = u.bio ?? '';
        _address.text = u.address ?? '';
        _editing = false;
      });
      ref.read(sessionProvider.notifier).onLogin(
          (await ref.read(tokenStoreProvider).read()) ?? '', u);
    } catch (e) {
      if (mounted) {
        setState(() => _error = friendlyError(e));
      }
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _save() async {
    setState(() => _busy = true);
    try {
      final data = <String, dynamic>{
        'name': _name.text.trim(),
      };
      if (_phone.text.trim().isNotEmpty) data['phone'] = _phone.text.trim();
      if (_bio.text.trim().isNotEmpty) data['bio'] = _bio.text.trim();
      if (user?.role == 'PROVIDER') {
        if (_address.text.trim().isNotEmpty) data['address'] = _address.text.trim();
      }
      await ref.read(apiClientProvider).put('/profile', data: data);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('Profile updated')));
        setState(() => _editing = false);
        _load();
      }
    } on DioException catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(friendlyError(e))));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _pickPhoto() async {
    final picker = ImagePicker();
    final xfile = await picker.pickImage(
        source: ImageSource.gallery, maxWidth: 1600, imageQuality: 85);
    if (xfile == null) return;
    try {
      setState(() => _busy = true);
      final form = FormData.fromMap({
        'file': await MultipartFile.fromFile(xfile.path, filename: 'photo.jpg'),
      });
      await ref.read(apiClientProvider).post('/profile/photo',
          data: form,
          options: Options(headers: {'Content-Type': 'multipart/form-data'}));
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
            const SnackBar(content: Text('Photo updated')));
        _load();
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

  void _cancelEdit() {
    setState(() {
      _editing = false;
      _name.text = user?.name ?? '';
      _phone.text = user?.phone ?? '';
      _bio.text = user?.bio ?? '';
      _address.text = user?.address ?? '';
    });
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);

    return Scaffold(
      appBar: AppBar(
        title: const Text('My Profile'),
        actions: [
          if (!_loading && user != null)
            IconButton(
              icon: Icon(_editing ? Icons.close : Icons.edit),
              onPressed: _editing ? _cancelEdit : () => setState(() => _editing = true),
              tooltip: _editing ? 'Cancel' : 'Edit profile',
            ),
        ],
      ),
      body: _loading
          ? const LoadingView(message: 'Loading profile...')
          : _error != null
              ? ErrorView(message: _error!, onRetry: _load)
              : user == null
                  ? const ErrorView(message: 'Could not load profile')
                  : _buildProfile(theme),
    );
  }

  Widget _buildProfile(ThemeData theme) {
    final isProvider = user?.role == 'PROVIDER';
    final avatarUrl = user?.photoPath != null
        ? AppConfig.resolvePhoto(user!.photoPath).toString()
        : null;

    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          // --- Avatar + Edit button ---
          Center(
            child: Stack(children: [
              CircleAvatar(
                radius: 52,
                backgroundColor: theme.colorScheme.primaryContainer,
                backgroundImage:
                    avatarUrl != null ? NetworkImage(avatarUrl) : null,
                child: avatarUrl == null
                    ? Icon(Icons.person, size: 52, color: theme.colorScheme.primary)
                    : null,
              ),
              if (_editing)
                Positioned(
                  right: -2,
                  bottom: -2,
                  child: GestureDetector(
                    onTap: _pickPhoto,
                    child: Container(
                      padding: const EdgeInsets.all(6),
                      decoration: BoxDecoration(
                        color: theme.colorScheme.primary,
                        shape: BoxShape.circle,
                      ),
                      child: Icon(Icons.camera_alt,
                          size: 18, color: theme.colorScheme.onPrimary),
                    ),
                  ),
                ),
            ]),
          ),
          const SizedBox(height: 12),

          // --- Name ---
          if (_editing)
            TextFormField(
              controller: _name,
              decoration: const InputDecoration(
                labelText: 'Full name',
                prefixIcon: Icon(Icons.person_outline),
              ),
            )
          else
            Center(
              child: Text(user!.name,
                  style: theme.textTheme.headlineSmall?.copyWith(
                      fontWeight: FontWeight.w600)),
            ),
          const SizedBox(height: 4),

          // --- Email + Role chip ---
          Center(
            child: Column(children: [
              Text(user!.email,
                  style: theme.textTheme.bodyMedium
                      ?.copyWith(color: theme.colorScheme.onSurfaceVariant)),
              const SizedBox(height: 6),
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Chip(
                    avatar: Icon(
                      isProvider ? Icons.build : Icons.person_search,
                      size: 16,
                    ),
                    label: Text(user!.role),
                    visualDensity: VisualDensity.compact,
                  ),
                  if (user?.status != null) ...[
                    const SizedBox(width: 6),
                    Chip(
                      avatar: Icon(
                        user!.status == 'ACTIVE'
                            ? Icons.check_circle
                            : Icons.warning_amber,
                        size: 16,
                        color: user!.status == 'ACTIVE' ? Colors.green : Colors.orange,
                      ),
                      label: Text(user!.status),
                      visualDensity: VisualDensity.compact,
                    ),
                  ],
                ],
              ),
            ]),
          ),

          const SizedBox(height: 24),
          const Divider(),
          const SizedBox(height: 8),

          // --- Phone ---
          _buildInfoRow(
            icon: Icons.phone_outlined,
            label: 'Phone',
            child: _editing
                ? TextFormField(
                    controller: _phone,
                    keyboardType: TextInputType.phone,
                    decoration: const InputDecoration(
                      hintText: 'Enter phone number',
                      isDense: true,
                    ),
                  )
                : Text(user?.phone?.isNotEmpty == true ? user!.phone! : 'Not set',
                    style: theme.textTheme.bodyLarge),
          ),
          const SizedBox(height: 16),

          // --- Bio ---
          _buildInfoRow(
            icon: Icons.info_outline,
            label: 'Bio',
            child: _editing
                ? TextFormField(
                    controller: _bio,
                    maxLines: 3,
                    decoration: const InputDecoration(
                      hintText: 'Tell others about yourself',
                      isDense: true,
                    ),
                  )
                : Text(
                    user?.bio?.isNotEmpty == true ? user!.bio! : 'No bio added yet',
                    style: theme.textTheme.bodyLarge,
                  ),
          ),

          // --- Provider-specific fields ---
          if (isProvider) ...[
            const SizedBox(height: 16),
            _buildInfoRow(
              icon: Icons.category_outlined,
              label: 'Category',
              child: Text(user?.category ?? 'N/A',
                  style: theme.textTheme.bodyLarge),
            ),
            const SizedBox(height: 16),
            _buildInfoRow(
              icon: Icons.location_on_outlined,
              label: 'Address',
              child: _editing
                  ? TextFormField(
                      controller: _address,
                      decoration: const InputDecoration(
                        hintText: 'Service address',
                        isDense: true,
                      ),
                    )
                  : Text(
                      user?.address?.isNotEmpty == true
                          ? user!.address!
                          : 'No address set',
                      style: theme.textTheme.bodyLarge,
                    ),
            ),
            const SizedBox(height: 16),

            // --- Stats row ---
            Row(
              children: [
                _buildStatBadge(
                  theme,
                  icon: Icons.star,
                  label: 'Rating',
                  value: user?.ratingAvg != null
                      ? '${user!.ratingAvg!.toStringAsFixed(1)} (${user?.ratingCount ?? 0})'
                      : 'No ratings',
                  color: Colors.amber,
                ),
                const SizedBox(width: 12),
                _buildStatBadge(
                  theme,
                  icon: Icons.work_outline,
                  label: 'Jobs',
                  value: '${user?.jobCount ?? 0}',
                  color: Colors.blue,
                ),
              ],
            ),
          ],

          // --- Receiver-specific ---
          if (!isProvider && user?.servicesReceivedCount != null) ...[
            const SizedBox(height: 16),
            _buildStatBadge(
              theme,
              icon: Icons.receipt_long,
              label: 'Services received',
              value: '${user!.servicesReceivedCount}',
              color: Colors.teal,
            ),
          ],

          const SizedBox(height: 28),

          // --- Save / Cancel buttons ---
          if (_editing)
            Row(
              children: [
                Expanded(
                  child: OutlinedButton(
                    onPressed: _busy ? null : _cancelEdit,
                    child: const Text('Cancel'),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: FilledButton(
                    onPressed: _busy ? null : _save,
                    child: _busy
                        ? const SizedBox(
                            height: 20,
                            width: 20,
                            child: CircularProgressIndicator(strokeWidth: 2))
                        : const Text('Save changes'),
                  ),
                ),
              ],
            ),
        ],
      ),
    );
  }

  Widget _buildInfoRow({
    required IconData icon,
    required String label,
    required Widget child,
  }) {
    final theme = Theme.of(context);
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Icon(icon, size: 20, color: theme.colorScheme.onSurfaceVariant),
        const SizedBox(width: 12),
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(label,
                  style: theme.textTheme.labelMedium?.copyWith(
                      color: theme.colorScheme.onSurfaceVariant)),
              const SizedBox(height: 2),
              child,
            ],
          ),
        ),
      ],
    );
  }

  Widget _buildStatBadge(
    ThemeData theme, {
    required IconData icon,
    required String label,
    required String value,
    required Color color,
  }) {
    return Expanded(
      child: Card(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          child: Row(
            children: [
              Icon(icon, size: 20, color: color),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(label,
                        style: theme.textTheme.labelSmall?.copyWith(
                            color: theme.colorScheme.onSurfaceVariant)),
                    Text(value,
                        style: theme.textTheme.bodyMedium
                            ?.copyWith(fontWeight: FontWeight.w600)),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
