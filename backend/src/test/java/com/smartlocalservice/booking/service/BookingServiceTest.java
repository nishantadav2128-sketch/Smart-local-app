package com.smartlocalservice.booking.service;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.location.service.LocationService;
import com.smartlocalservice.notification.service.NotificationService;
import com.smartlocalservice.provider.domain.ServiceListing;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceListingRepository;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.receiver.dto.BookingRequest;
import com.smartlocalservice.receiver.repository.ServiceReceiverRepository;
import com.smartlocalservice.user.domain.Role;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BookingServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private ServiceListingRepository listingRepository;
    @Mock private ServiceProviderRepository providerRepository;
    @Mock private ServiceReceiverRepository receiverRepository;
    @Mock private LocationService locationService;
    @Mock private NotificationService notificationService;

    @InjectMocks private BookingService bookingService;

    private ServiceProvider provider;
    private ServiceReceiver receiver;
    private ServiceListing listing;
    private User providerUser;
    private User receiverUser;

    @BeforeEach
    void setUp() {
        providerUser = mock(User.class);
        when(providerUser.getId()).thenReturn(1L);
        when(providerUser.getName()).thenReturn("Provider One");
        when(providerUser.getEmail()).thenReturn("provider@test.com");

        receiverUser = mock(User.class);
        when(receiverUser.getId()).thenReturn(2L);
        when(receiverUser.getName()).thenReturn("Receiver One");
        when(receiverUser.getEmail()).thenReturn("receiver@test.com");

        provider = mock(ServiceProvider.class);
        when(provider.getId()).thenReturn(10L);
        when(provider.getUser()).thenReturn(providerUser);
        when(provider.getCategory()).thenReturn("ELECTRICIAN");
        when(provider.getLatitude()).thenReturn(12.9716);
        when(provider.getLongitude()).thenReturn(77.5946);
        when(provider.getServiceRadiusKm()).thenReturn(new BigDecimal("3.00"));

        receiver = mock(ServiceReceiver.class);
        when(receiver.getId()).thenReturn(20L);
        when(receiver.getUser()).thenReturn(receiverUser);

        listing = mock(ServiceListing.class);
        when(listing.getId()).thenReturn(100L);
        when(listing.getProvider()).thenReturn(provider);
        when(listing.getCategory()).thenReturn("ELECTRICIAN");
        when(listing.getTitle()).thenReturn("Home wiring");
        when(listing.isActive()).thenReturn(true);
    }

    private BookingRequest buildRequest() {
        BookingRequest req = new BookingRequest();
        req.setListingId(100L);
        req.setLatitude(12.9750);
        req.setLongitude(77.6000);
        req.setAddress("Test address");
        req.setDescription("Test description");
        return req;
    }

    private Booking buildBooking(BookingStatus status) {
        Booking b = mock(Booking.class);
        when(b.getReceiver()).thenReturn(receiver);
        when(b.getProvider()).thenReturn(provider);
        when(b.getListing()).thenReturn(listing);
        when(b.getStatus()).thenReturn(status);
        when(b.getAddress()).thenReturn("Test address");
        when(b.getLatitude()).thenReturn(12.9750);
        when(b.getLongitude()).thenReturn(77.6000);
        return b;
    }

    @Test
    void createBooking_withinRadius_succeeds() {
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));
        when(locationService.withinRadius(12.9716, 77.5946, 12.9750, 77.6000, 3.0))
                .thenReturn(true);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        Booking result = bookingService.create(receiver, buildRequest());

        assertThat(result.getStatus()).isEqualTo(BookingStatus.PENDING);
        verify(notificationService).notifyProviderNewBooking(
                eq("provider@test.com"), eq("Receiver One"), eq("Home wiring"), eq("Test address"), any());
    }

    @Test
    void createBooking_outOfRadius_throws() {
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));
        when(locationService.withinRadius(12.9716, 77.5946, 12.9750, 77.6000, 3.0))
                .thenReturn(false);

        assertThatThrownBy(() -> bookingService.create(receiver, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("PROVIDER_OUT_OF_RADIUS"));
    }

    @Test
    void createBooking_inactiveListing_throws() {
        when(listing.isActive()).thenReturn(false);
        when(listingRepository.findById(100L)).thenReturn(Optional.of(listing));

        assertThatThrownBy(() -> bookingService.create(receiver, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("LISTING_INACTIVE"));
    }

    @Test
    void createBooking_listingNotFound_throws() {
        when(listingRepository.findById(999L)).thenReturn(Optional.empty());
        BookingRequest req = buildRequest();
        req.setListingId(999L);

        assertThatThrownBy(() -> bookingService.create(receiver, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("LISTING_NOT_FOUND"));
    }

    @Test
    void respondAccept_changesStatusToAccepted() {
        Booking booking = buildBooking(BookingStatus.PENDING);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Booking result = bookingService.respond(provider, 500L, true, null);

        verify(booking).setStatus(BookingStatus.ACCEPTED);
        verify(booking).setRespondedAt(any(Instant.class));
        verify(notificationService).notifyReceiverBookingAccepted(
                eq("receiver@test.com"), eq("Provider One"), eq("Home wiring"));
    }

    @Test
    void respondReject_changesStatusToRejected() {
        Booking booking = buildBooking(BookingStatus.PENDING);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Booking result = bookingService.respond(provider, 500L, false, "Busy");

        verify(booking).setStatus(BookingStatus.REJECTED);
        verify(booking).setRejectReason("Busy");
    }

    @Test
    void respondOnNonPendingBooking_throws() {
        Booking booking = buildBooking(BookingStatus.ACCEPTED);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.respond(provider, 500L, true, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("INVALID_BOOKING_STATE"));
    }

    @Test
    void completeBooking_notAccepted_throws() {
        Booking booking = buildBooking(BookingStatus.PENDING);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.complete(provider, 500L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("INVALID_BOOKING_STATE"));
    }

    @Test
    void completeBooking_succeedsAndIncrementsCounters() {
        Booking booking = buildBooking(BookingStatus.ACCEPTED);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        bookingService.complete(provider, 500L);

        verify(providerRepository).incrementJobCount(10L);
        verify(receiverRepository).incrementServicesReceivedCount(20L);
        verify(notificationService).notifyReceiverJobCompleted(
                eq("receiver@test.com"), eq("Provider One"), eq("Home wiring"));
    }

    @Test
    void cancelBooking_notPending_throws() {
        Booking booking = buildBooking(BookingStatus.ACCEPTED);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.cancel(receiver, 500L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("INVALID_BOOKING_STATE"));
    }

    @Test
    void cancelBooking_notOwner_throws() {
        Booking booking = buildBooking(BookingStatus.PENDING);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        ServiceReceiver other = mock(ServiceReceiver.class);
        when(other.getId()).thenReturn(999L);

        assertThatThrownBy(() -> bookingService.cancel(other, 500L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("NOT_OWNER"));
    }

    @Test
    void cancelBooking_succeeds() {
        Booking booking = buildBooking(BookingStatus.PENDING);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(bookingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        bookingService.cancel(receiver, 500L);

        verify(booking).setStatus(BookingStatus.CANCELLED);
        verify(notificationService).notifyProviderBookingCancelled(
                eq("provider@test.com"), eq("Receiver One"), eq("Home wiring"));
    }

    @Test
    void bookingNotFound_throws() {
        when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.respond(provider, 999L, true, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("BOOKING_NOT_FOUND"));
    }
}
