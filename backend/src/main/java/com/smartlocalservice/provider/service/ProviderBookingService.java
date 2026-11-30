package com.smartlocalservice.provider.service;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.dto.BookingStatusDto;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.booking.service.BookingService;
import com.smartlocalservice.common.dto.PageResponse;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.location.service.LocationService;
import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.dto.ProviderBookingResponse;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Provider-side booking actions (lld.md §3.4): queue view + accept/reject/complete + stats. */
@Service
public class ProviderBookingService {

    private final BookingService bookingService;
    private final BookingRepository bookingRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceListingRepository listingRepository;
    private final LocationService locationService;

    public ProviderBookingService(BookingService bookingService,
                                  BookingRepository bookingRepository,
                                  ServiceProviderRepository providerRepository,
                                  ServiceListingRepository listingRepository,
                                  LocationService locationService) {
        this.bookingService = bookingService;
        this.bookingRepository = bookingRepository;
        this.providerRepository = providerRepository;
        this.listingRepository = listingRepository;
        this.locationService = locationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProviderBookingResponse> listBookings(Long providerUserId, String status,
                                                              int page, int size) {
        ServiceProvider provider = requireProvider(providerUserId);
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "requestedAt"));
        Page<Booking> result = (status == null || status.isBlank())
                ? bookingRepository.findByProviderId(provider.getId(), pageRequest)
                : bookingRepository.findByProviderIdAndStatus(provider.getId(),
                        parseStatus(status), pageRequest);
        return PageResponse.from(result.map(b -> toDto(provider, b)));
    }

    @Transactional
    public BookingStatusDto accept(Long providerUserId, Long bookingId) {
        ServiceProvider provider = requireProvider(providerUserId);
        Booking booking = bookingService.respond(provider, bookingId, true, null);
        return new BookingStatusDto(booking.getId(), booking.getStatus().name(),
                "Booking accepted; receiver notified");
    }

    @Transactional
    public BookingStatusDto reject(Long providerUserId, Long bookingId, String reason) {
        ServiceProvider provider = requireProvider(providerUserId);
        Booking booking = bookingService.respond(provider, bookingId, false, reason);
        return new BookingStatusDto(booking.getId(), booking.getStatus().name(),
                "Booking rejected; receiver notified");
    }

    @Transactional
    public BookingStatusDto complete(Long providerUserId, Long bookingId) {
        ServiceProvider provider = requireProvider(providerUserId);
        Booking booking = bookingService.complete(provider, bookingId);
        return new BookingStatusDto(booking.getId(), booking.getStatus().name(),
                "Marked complete; receiver can now rate");
    }

    @Transactional(readOnly = true)
    public ProviderStats stats(Long providerUserId) {
        ServiceProvider provider = requireProvider(providerUserId);
        long pending = bookingRepository.countByProviderIdAndStatus(provider.getId(), BookingStatus.PENDING);
        long activeListings = listingRepository.countByProviderIdAndActiveTrue(provider.getId());
        return new ProviderStats(provider.getRatingAvg(), provider.getRatingCount(), provider.getJobCount(),
                pending, activeListings);
    }

private ProviderBookingResponse toDto(ServiceProvider provider, Booking booking) {
        double distanceKm = locationService.distanceKm(
                provider.getLatitude(), provider.getLongitude(),
                booking.getLatitude(), booking.getLongitude());
        return new ProviderBookingResponse(booking.getId(), booking.getListing().getId(),
                booking.getListing().getTitle(), booking.getReceiver().getUser().getId(),
                booking.getReceiver().getUser().getName(),
                booking.getPhone() != null ? booking.getPhone() : booking.getReceiver().getUser().getPhone(),
                booking.getStatus().name(),
                booking.getAddress(), booking.getDescription(),
                booking.getLatitude(), booking.getLongitude(), Math.round(distanceKm * 100.0) / 100.0,
                booking.getRequestedAt());
    }

    private BookingStatus parseStatus(String status) {
        try {
            return BookingStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Unknown booking status: " + status);
        }
    }

    private ServiceProvider requireProvider(Long userId) {
        return providerRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PROVIDER_NOT_FOUND, "Provider profile not found"));
    }

    public record ProviderStats(java.math.BigDecimal ratingAvg, Integer ratingCount, Integer jobCount,
                                long pendingBookings, long activeListings) {
    }
}
