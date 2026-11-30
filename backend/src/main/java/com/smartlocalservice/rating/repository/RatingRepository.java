package com.smartlocalservice.rating.repository;

import com.smartlocalservice.rating.domain.Rating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    boolean existsByBookingId(Long bookingId);

    Optional<Rating> findByBookingId(Long bookingId);

    long countByProviderId(Long providerId);

    @Query("select coalesce(avg(r.stars), 0.0) from Rating r where r.provider.id = :providerId")
    double averageStarsForProvider(@Param("providerId") Long providerId);

    @Query("select coalesce(avg(r.stars), 0.0) from Rating r")
    double averageAllStars();
}
