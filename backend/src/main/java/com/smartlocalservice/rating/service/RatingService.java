package com.smartlocalservice.rating.service;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.domain.BookingStatus;
import com.smartlocalservice.booking.repository.BookingRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import com.smartlocalservice.provider.domain.ServiceProvider;
import com.smartlocalservice.provider.repository.ServiceProviderRepository;
import com.smartlocalservice.rating.domain.Rating;
import com.smartlocalservice.rating.dto.RatingRequest;
import com.smartlocalservice.rating.dto.RatingResponse;
import com.smartlocalservice.rating.repository.RatingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rate once per booking, only when COMPLETED; recompute provider aggregate in
 * the same transaction (lld.md §4.5, §5.2).
 */
@Service
public class RatingService {

    private final RatingRepository ratingRepository;
    private final BookingRepository bookingRepository;
    private final ServiceProviderRepository providerRepository;

    public RatingService(RatingRepository ratingRepository,
                         BookingRepository bookingRepository,
                         ServiceProviderRepository providerRepository) {
        this.ratingRepository = ratingRepository;
        this.bookingRepository = bookingRepository;
        this.providerRepository = providerRepository;
    }

    @Transactional
    public RatingResponse rate(Long receiverUserId, Long bookingId, RatingRequest request) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found"));

        if (!booking.getReceiver().getUser().getId().equals(receiverUserId)) {
            throw new BusinessException(ErrorCode.NOT_OWNER, "You can only rate your own bookings");
        }
        if (booking.getStatus() != BookingStatus.COMPLETED) {
            throw new BusinessException(ErrorCode.BOOKING_NOT_COMPLETED,
                    "Bookings can only be rated after completion");
        }
        if (ratingRepository.existsByBookingId(bookingId)) {
            throw new BusinessException(ErrorCode.RATING_ALREADY_EXISTS, "This booking has already been rated");
        }

        Rating rating = new Rating();
        rating.setBooking(booking);
        rating.setReceiver(booking.getReceiver());
        rating.setProvider(booking.getProvider());
        rating.setStars(request.getStars());
        rating.setComment(request.getComment());
        rating = ratingRepository.save(rating);

        ServiceProvider provider = recomputeAggregate(booking.getProvider());
        return new RatingResponse(rating.getId(), rating.getStars(), provider.getRatingAvg());
    }

    private ServiceProvider recomputeAggregate(ServiceProvider provider) {
        int newCount = (int) ratingRepository.countByProviderId(provider.getId());
        double avg = ratingRepository.averageStarsForProvider(provider.getId());
        provider.setRatingCount(newCount);
        provider.setRatingAvg(java.math.BigDecimal.valueOf(avg).setScale(1, java.math.RoundingMode.HALF_UP));
        return providerRepository.save(provider);
    }
}
