package com.smartlocalservice.booking.service;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.location.service.LocationService;
import com.smartlocalservice.notification.service.NotificationService;
import com.smartlocalservice.provider.domain.ServiceListing;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.dto.BookingRequest;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Booking lifecycle state machine (lld.md §2.2, §4.4, §5.2):
 * PENDING → ACCEPTED → COMPLETED; PENDING → REJECTED; PENDING → CANCELLED.
 */
@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final ServiceListingRepository listingRepository;
    private final ServiceProviderRepository providerRepository;
    private final ServiceReceiverRepository receiverRepository;
    private final LocationService locationService;
    private final NotificationService notificationService;

    public BookingService(BookingRepository bookingRepository,
                          ServiceListingRepository listingRepository,
                          ServiceProviderRepository providerRepository,
                          ServiceReceiverRepository receiverRepository,
                          LocationService locationService,
                          NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.listingRepository = listingRepository;
        this.providerRepository = providerRepository;
        this.receiverRepository = receiverRepository;
        this.locationService = locationService;
        this.notificationService = notificationService;
    }

    @Transactional
    public Booking create(ServiceReceiver receiver, BookingRequest dto) {
        ServiceListing listing = listingRepository.findById(dto.getListingId())
                .orElseThrow(() -> new BusinessException(ErrorCode.LISTING_NOT_FOUND, "Listing not found"));
        if (!listing.isActive()) {
            throw new BusinessException(ErrorCode.LISTING_INACTIVE, "This listing is no longer active");
        }
        ServiceProvider provider = listing.getProvider();

        double radiusKm = provider.getServiceRadiusKm().doubleValue();
        if (!locationService.withinRadius(provider.getLatitude(), provider.getLongitude(),
                dto.getLatitude(), dto.getLongitude(), radiusKm)) {
            throw new BusinessException(ErrorCode.PROVIDER_OUT_OF_RADIUS,
                    "This provider is outside your " + radiusKm + " km service radius");
        }

        Booking booking = new Booking();
        booking.setReceiver(receiver);
        booking.setProvider(provider);
        booking.setListing(listing);
        booking.setStatus(BookingStatus.PENDING);
        booking.setAddress(dto.getAddress());
        booking.setDescription(dto.getDescription());
        booking.setPhone(dto.getPhone());
        booking.setLatitude(dto.getLatitude());
        booking.setLongitude(dto.getLongitude());
        booking.setRequestedAt(Instant.now());
        booking = bookingRepository.save(booking);

        notificationService.notifyProviderNewBooking(
                provider.getUser().getEmail(),
                receiver.getUser().getName(),
                listing.getTitle(),
                dto.getAddress(),
                dto.getPhone());
        return booking;
    }

    @Transactional
    public Booking respond(ServiceProvider provider, Long bookingId, boolean accept, String reason) {
        Booking booking = requireBooking(bookingId);
        requireProviderOfBooking(provider, booking);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_BOOKING_STATE,
                    "Only PENDING bookings can be accepted or rejected");
        }

        if (accept) {
            booking.setStatus(BookingStatus.ACCEPTED);
            booking.setRespondedAt(Instant.now());
            notificationService.notifyReceiverBookingAccepted(
                    booking.getReceiver().getUser().getEmail(),
                    provider.getUser().getName(),
                    booking.getListing().getTitle());
        } else {
            booking.setStatus(BookingStatus.REJECTED);
            booking.setRespondedAt(Instant.now());
            booking.setRejectReason(reason);
            notificationService.notifyReceiverBookingRejected(
                    booking.getReceiver().getUser().getEmail(),
                    provider.getUser().getName(),
                    booking.getListing().getTitle(),
                    reason);
        }
        return bookingRepository.save(booking);
    }

    @Transactional
    public Booking complete(ServiceProvider provider, Long bookingId) {
        Booking booking = requireBooking(bookingId);
        requireProviderOfBooking(provider, booking);
        if (booking.getStatus() != BookingStatus.ACCEPTED) {
            throw new BusinessException(ErrorCode.INVALID_BOOKING_STATE,
                    "Only ACCEPTED bookings can be marked complete");
        }

        booking.setStatus(BookingStatus.COMPLETED);
        booking.setCompletedAt(Instant.now());

        providerRepository.incrementJobCount(booking.getProvider().getId());
        receiverRepository.incrementServicesReceivedCount(booking.getReceiver().getId());

        notificationService.notifyReceiverJobCompleted(
                booking.getReceiver().getUser().getEmail(),
                booking.getProvider().getUser().getName(),
                booking.getListing().getTitle());
        return bookingRepository.save(booking);
    }

    @Transactional
    public Booking cancel(ServiceReceiver receiver, Long bookingId) {
        Booking booking = requireBooking(bookingId);
        if (!booking.getReceiver().getId().equals(receiver.getId())) {
            throw new BusinessException(ErrorCode.NOT_OWNER, "You can only cancel your own bookings");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException(ErrorCode.INVALID_BOOKING_STATE,
                    "Bookings can only be cancelled while PENDING");
        }
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setRespondedAt(Instant.now());
        booking = bookingRepository.save(booking);

        notificationService.notifyProviderBookingCancelled(
                booking.getProvider().getUser().getEmail(),
                receiver.getUser().getName(),
                booking.getListing().getTitle());
        return booking;
    }

    private Booking requireBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found"));
    }

    private void requireProviderOfBooking(ServiceProvider provider, Booking booking) {
        if (!booking.getProvider().getId().equals(provider.getId())) {
            throw new BusinessException(ErrorCode.NOT_PROVIDER_OF_BOOKING,
                    "You are not the provider of this booking");
        }
    }
}
