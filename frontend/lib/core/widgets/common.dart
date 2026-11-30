import 'package:flutter/material.dart';

import '../config/constants.dart';

class LoadingView extends StatelessWidget {
  final String? message;
  const LoadingView({super.key, this.message});

  @override
  Widget build(BuildContext context) => Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          const CircularProgressIndicator(),
          if (message != null) ...[
            const SizedBox(height: 12),
            Text(message!),
          ],
        ]),
      );
}

class ErrorView extends StatelessWidget {
  final String message;
  final VoidCallback? onRetry;
  const ErrorView({super.key, required this.message, this.onRetry});

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            const Icon(Icons.error_outline, size: 40, color: Colors.redAccent),
            const SizedBox(height: 12),
            Text(message, textAlign: TextAlign.center),
            if (onRetry != null) ...[
              const SizedBox(height: 12),
              FilledButton.tonal(onPressed: onRetry, child: const Text('Retry')),
            ],
          ]),
        ),
      );
}

class EmptyView extends StatelessWidget {
  final String message;
  final IconData icon;
  const EmptyView({super.key, required this.message, this.icon = Icons.inbox_outlined});

  @override
  Widget build(BuildContext context) => Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Icon(icon, size: 44, color: Colors.grey),
          const SizedBox(height: 8),
          Text(message, style: const TextStyle(color: Colors.grey)),
        ]),
      );
}

/// Read-only + input star rating (lld.md §3.6).
class StarRating extends StatelessWidget {
  final double value;
  final ValueChanged<int>? onChanged;
  final int max;
  final double size;
  const StarRating({super.key, required this.value, this.onChanged, this.max = 5, this.size = 22});

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: List.generate(max, (i) {
        final filled = value >= i + 0.75;
        final half = !filled && value >= i + 0.25;
        final icon = filled
            ? Icons.star
            : half
                ? Icons.star_half
                : Icons.star_border;
        return IconButton(
          visualDensity: VisualDensity.compact,
          onPressed: onChanged == null ? null : () => onChanged!(i + 1),
          icon: Icon(icon, size: size, color: Colors.amber),
        );
      }),
    );
  }
}

class CategoryChip extends StatelessWidget {
  final String code;
  final bool selected;
  final VoidCallback? onTap;
  const CategoryChip({super.key, required this.code, this.selected = false, this.onTap});

  @override
  Widget build(BuildContext context) {
    return FilterChip(
      selected: selected,
      onSelected: (_) => onTap?.call(),
      label: Text(AppConstants.serviceCategories[code] ?? code),
    );
  }
}

String priceLabel(num price, String unit) =>
    '₹$price${AppConstants.priceUnits[unit] ?? ''}';
