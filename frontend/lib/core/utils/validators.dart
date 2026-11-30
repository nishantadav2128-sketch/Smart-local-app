/// Form validators (lld.md §7.5).
class Validators {
  static String? email(String? v) {
    final value = v?.trim() ?? '';
    if (value.isEmpty) return 'Email is required';
    if (!RegExp(r'^[\w.+-]+@[\w-]+\.[\w.-]+$').hasMatch(value)) {
      return 'Enter a valid email';
    }
    return null;
  }

  static String? password(String? v) {
    final value = v ?? '';
    if (value.isEmpty) return 'Password is required';
    if (value.length < 8) return 'At least 8 characters';
    if (!RegExp(r'[A-Za-z]').hasMatch(value) || !RegExp(r'\d').hasMatch(value)) {
      return 'Mix letters and numbers';
    }
    return null;
  }

  static String? otp(String? v) {
    final value = v?.trim() ?? '';
    if (value.length != 6 || int.tryParse(value) == null) return 'Enter the 6-digit code';
    return null;
  }

  static String? required(String? v, {String field = 'This field'}) {
    if ((v ?? '').trim().isEmpty) return '$field is required';
    return null;
  }

  static String? price(String? v) {
    final value = v?.trim() ?? '';
    if (value.isEmpty) return 'Price is required';
    final n = num.tryParse(value);
    if (n == null || n <= 0) return 'Enter a positive amount';
    if (n > 99999999) return 'Too large';
    return null;
  }
}
