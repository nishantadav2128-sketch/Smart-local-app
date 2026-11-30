package com.smartlocalservice.rating.service;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.rating.domain.Rating;
import com.smartlocalservice.rating.dto.RatingRequest;
import com.smartlocalservice.rating.dto.RatingResponse;
import com.smartlocalservice.rating.repository.RatingRepository;
import com.smartlocalservice.receiver.domain.ServiceReceiver;
import com.smartlocalservice.user.domain.User;
import com.smartlocalservice.user.domain.Role;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RatingServiceTest {

    @Mock private RatingRepository ratingRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private ServiceProviderRepository providerRepository;

    @InjectMocks private RatingService ratingService;

    private User receiverUser;
    private User providerUser;
    private ServiceReceiver receiver;
    private ServiceProvider provider;
    private Booking booking;

    @BeforeEach
    void setUp() {
        receiverUser = new User();
        receiverUser.setId(2L);
        receiverUser.setName("Receiver");
        receiverUser.setRole(Role.RECEIVER);
        receiverUser.setStatus(UserStatus.ACTIVE);

        providerUser = new User();
        providerUser.setId(1L);
        providerUser.setName("Provider");
        providerUser.setRole(Role.PROVIDER);
        providerUser.setStatus(UserStatus.ACTIVE);

        receiver = new ServiceReceiver();
        receiver.setUser(receiverUser);

        provider = new ServiceProvider();
        provider.setUser(providerUser);
        provider.setCategory("ELECTRICIAN");
        provider.setRatingAvg(BigDecimal.ZERO);
        provider.setRatingCount(0);

        booking = new Booking();
        booking.setReceiver(receiver);
        booking.setProvider(provider);
        booking.setStatus(BookingStatus.COMPLETED);
    }

    private RatingRequest buildRequest() {
        RatingRequest req = new RatingRequest();
        req.setStars(5);
        req.setComment("Great service");
        return req;
    }

    @Test
    void rateBooking_completedBooking_succeeds() {
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(ratingRepository.existsByBookingId(500L)).thenReturn(false);
        when(ratingRepository.save(any(Rating.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ratingRepository.countByProviderId(provider.getId())).thenReturn(1L);
        when(ratingRepository.averageStarsForProvider(provider.getId())).thenReturn(5.0);
        when(providerRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RatingResponse result = ratingService.rate(2L, 500L, buildRequest());

        assertThat(result.stars()).isEqualTo(5);
        verify(providerRepository).save(provider);
    }

    @Test
    void rateBooking_notCompleted_throws() {
        booking.setStatus(BookingStatus.ACCEPTED);
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> ratingService.rate(2L, 500L, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("BOOKING_NOT_COMPLETED"));
    }

    @Test
    void rateBooking_alreadyRated_throws() {
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));
        when(ratingRepository.existsByBookingId(500L)).thenReturn(true);

        assertThatThrownBy(() -> ratingService.rate(2L, 500L, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("RATING_ALREADY_EXISTS"));
    }

    @Test
    void rateBooking_notOwner_throws() {
        when(bookingRepository.findById(500L)).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> ratingService.rate(999L, 500L, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("NOT_OWNER"));
    }

    @Test
    void rateBooking_bookingNotFound_throws() {
        when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ratingService.rate(2L, 999L, buildRequest()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode().name())
                        .isEqualTo("BOOKING_NOT_FOUND"));
    }
}
