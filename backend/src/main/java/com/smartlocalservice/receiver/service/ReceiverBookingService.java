package com.smartlocalservice.receiver.service;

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
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.dto.BookingRequest;
import com.smartlocalservice.receiver.dto.BookingResponse;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Receiver-side booking flows (lld.md §3.5). */
@Service
public class ReceiverBookingService {

    private final BookingService bookingService;
    private final BookingRepository bookingRepository;
    private final ServiceReceiverRepository receiverRepository;
    private final LocationService locationService;

    public ReceiverBookingService(BookingService bookingService,
                                  BookingRepository bookingRepository,
                                  ServiceReceiverRepository receiverRepository,
                                  LocationService locationService) {
        this.bookingService = bookingService;
        this.bookingRepository = bookingRepository;
        this.receiverRepository = receiverRepository;
        this.locationService = locationService;
    }

    @Transactional
    public BookingCreated create(Long receiverUserId, BookingRequest dto) {
        ServiceReceiver receiver = requireReceiver(receiverUserId);
        Booking booking = bookingService.create(receiver, dto);
        ServiceProvider provider = booking.getProvider();
        double distanceKm = locationService.distanceKm(
                provider.getLatitude(), provider.getLongitude(),
                booking.getLatitude(), booking.getLongitude());
        return new BookingCreated(booking.getId(), booking.getStatus().name(),
                provider.getUser().getName(), Math.round(distanceKm * 10.0) / 10.0,
                "Booking request sent to provider");
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listBookings(Long receiverUserId, String status, int page, int size) {
        ServiceReceiver receiver = requireReceiver(receiverUserId);
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "requestedAt"));
        Page<Booking> result = (status == null || status.isBlank())
                ? bookingRepository.findByReceiverId(receiver.getId(), pageRequest)
                : bookingRepository.findByReceiverIdAndStatus(receiver.getId(),
                        parseStatus(status), pageRequest);
        return PageResponse.from(result.map(this::toDto));
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long receiverUserId, Long bookingId) {
        Booking booking = requireBooking(bookingId);
        requireOwner(receiverUserId, booking);
        return toDto(booking);
    }

    @Transactional
    public BookingStatusDto cancel(Long receiverUserId, Long bookingId) {
        ServiceReceiver receiver = requireReceiver(receiverUserId);
        Booking booking = bookingService.cancel(receiver, bookingId);
        return new BookingStatusDto(booking.getId(), booking.getStatus().name(), "Booking cancelled");
    }

private BookingResponse toDto(Booking booking) {
        ServiceProvider provider = booking.getProvider();
        double distanceKm = locationService.distanceKm(
                provider.getLatitude(), provider.getLongitude(),
                booking.getLatitude(), booking.getLongitude());
        return new BookingResponse(booking.getId(), booking.getListing().getId(),
                booking.getListing().getTitle(),
                provider.getUser().getId(), provider.getUser().getName(), provider.getUser().getPhotoPath(),
                booking.getStatus().name(), booking.getAddress(), booking.getDescription(),
                booking.getLatitude(), booking.getLongitude(), Math.round(distanceKm * 100.0) / 100.0,
                booking.getRequestedAt(), booking.getRespondedAt(), booking.getCompletedAt(),
                booking.getRejectReason(), provider.getUser().getPhone());
    }

    private BookingStatus parseStatus(String status) {
        try {
            return BookingStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Unknown booking status: " + status);
        }
    }

    private ServiceReceiver requireReceiver(Long userId) {
        return receiverRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Receiver profile not found"));
    }

    private Booking requireBooking(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found"));
    }

    private void requireOwner(Long receiverUserId, Booking booking) {
        if (!booking.getReceiver().getUser().getId().equals(receiverUserId)) {
            throw new BusinessException(ErrorCode.NOT_OWNER, "You do not own this booking");
        }
    }

    public record BookingCreated(Long id, String status, String providerName, Double distanceKm, String message) {
    }
}
