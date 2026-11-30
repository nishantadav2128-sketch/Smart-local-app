/// Shared enums + light JSON helpers (lld.md §7.5).
class UserRole {
  static const provider = 'PROVIDER';
  static const receiver = 'RECEIVER';
  static const admin = 'ADMIN';
}

class BookingStatus {
  static const pending = 'PENDING';
  static const accepted = 'ACCEPTED';
  static const completed = 'COMPLETED';
  static const cancelled = 'CANCELLED';
  static const rejected = 'REJECTED';
}

class OtpPurpose {
  static const register = 'REGISTER';
  static const passwordReset = 'PASSWORD_RESET';
}

class ApiUser {
  final int id;
  final String name;
  final String email;
  final String role;
  final String status;
  final String? photoPath;
  final String? phone;
  final String? bio;
  final String? category;
  final String? address;
  final num? ratingAvg;
  final int? ratingCount;
  final int? jobCount;
  final int? servicesReceivedCount;
  ApiUser.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        name = (j['name'] ?? '') as String,
        email = (j['email'] ?? '') as String,
        role = (j['role'] ?? '') as String,
        status = (j['status'] ?? 'ACTIVE') as String,
        photoPath = j['photoPath'] as String?,
        phone = j['phone'] as String?,
        bio = j['bio'] as String?,
        category = j['category'] as String?,
        address = j['address'] as String?,
        ratingAvg = j['ratingAvg'] as num?,
        ratingCount = j['ratingCount'] as int?,
        jobCount = j['jobCount'] as int?,
        servicesReceivedCount = j['servicesReceivedCount'] as int?;
}

class ServiceListingDto {
  final int id;
  final int providerId;
  final String providerName;
  final String category;
  final String title;
  final String description;
  final num price;
  final String priceUnit;
  final bool active;
  final num? ratingAvg;
  final int? ratingCount;
  final num? distanceKm;
  final double? providerLat;
  final double? providerLng;

  /// Accepts both shapes:
  ///  - provider listing rows: {id, title, ...}
  ///  - receiver search hits:  {listingId, listingTitle, ...}
  ServiceListingDto.fromJson(Map<String, dynamic> j)
      : id = (j['id'] ?? j['listingId'] ?? 0) as int,
        providerId = (j['providerId'] ?? 0) as int,
        providerName = (j['providerName'] ?? '') as String,
        category = (j['category'] ?? '') as String,
        title = (j['title'] ?? j['listingTitle'] ?? '') as String,
        description = (j['description'] ?? '') as String,
        price = (j['price'] ?? 0) as num,
        priceUnit = (j['priceUnit'] ?? 'PER_HOUR') as String,
        active = (j['active'] ?? true) as bool,
        ratingAvg = j['ratingAvg'] as num?,
        ratingCount = j['ratingCount'] as int?,
        distanceKm = j['distanceKm'] as num?,
        providerLat = _toDouble(j['providerLatitude'] ?? j['providerLat']),
        providerLng = _toDouble(j['providerLongitude'] ?? j['providerLng']);

  static double? _toDouble(Object? v) =>
      v == null ? null : (v as num).toDouble();

  Map<String, dynamic> toJson() => {
        'id': id, 'providerId': providerId, 'providerName': providerName,
        'category': category, 'title': title, 'description': description,
        'price': price, 'priceUnit': priceUnit, 'active': active,
        if (providerLat != null) 'providerLatitude': providerLat,
        if (providerLng != null) 'providerLongitude': providerLng,
      };
}

class BookingDto {
  final int id;
  final int listingId;
  final String listingTitle;
  final String categoryName;
  final num price;
  final String priceUnit;
  final int receiverId;
  final String receiverName;
  final int providerId;
  final String providerName;
  final String status;
  final String address;
  final String description;
  final DateTime? createdAt;
  final String? receiverPhone;
  final String? providerPhone;
  BookingDto.fromJson(Map<String, dynamic> j)
      : id = j['id'] as int,
        listingId = (j['listingId'] ?? 0) as int,
        listingTitle = (j['listingTitle'] ?? '') as String,
        categoryName = (j['categoryName'] ?? '') as String,
        price = (j['price'] ?? 0) as num,
        priceUnit = (j['priceUnit'] ?? '') as String,
        receiverId = (j['receiverId'] ?? 0) as int,
        receiverName = (j['receiverName'] ?? '') as String,
        providerId = (j['providerId'] ?? 0) as int,
        providerName = (j['providerName'] ?? '') as String,
        status = (j['status'] ?? '') as String,
        address = (j['address'] ?? '') as String,
        description = (j['description'] ?? '') as String,
        createdAt = _parseDateTime(j['createdAt']),
        receiverPhone = j['receiverPhone'] as String?,
        providerPhone = j['providerPhone'] as String?;

  static DateTime? _parseDateTime(Object? v) {
    if (v == null || v is! String || v.isEmpty) return null;
    return DateTime.tryParse(v);
  }
}

class PageDto<T> {
  final List<T> items;
  final int page, size, totalElements, totalPages;
  PageDto({
    required this.items,
    required this.page,
    required this.size,
    required this.totalElements,
    required this.totalPages,
  });
  factory PageDto.fromJson(Map<String, dynamic> j, T Function(Map<String, dynamic>) parse) =>
      PageDto(
        items: ((j['items'] ?? []) as List).map((e) => parse(e as Map<String, dynamic>)).toList(),
        page: (j['page'] ?? 0) as int,
        size: (j['size'] ?? 0) as int,
        totalElements: (j['totalElements'] ?? 0) as int,
        totalPages: (j['totalPages'] ?? 0) as int,
      );
}
