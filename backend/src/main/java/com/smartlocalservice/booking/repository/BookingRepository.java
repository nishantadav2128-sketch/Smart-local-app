package com.smartlocalservice.booking.repository;

import com.smartlocalservice.booking.domain.Booking;
import com.smartlocalservice.booking.domain.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"receiver", "receiver.user", "provider", "provider.user", "listing"})
    Page<Booking> findByProviderId(Long providerId, Pageable pageable);

    @EntityGraph(attributePaths = {"receiver", "receiver.user", "provider", "provider.user", "listing"})
    Page<Booking> findByProviderIdAndStatus(Long providerId, BookingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"receiver", "receiver.user", "provider", "provider.user", "listing"})
    Page<Booking> findByReceiverId(Long receiverId, Pageable pageable);

    @EntityGraph(attributePaths = {"receiver", "receiver.user", "provider", "provider.user", "listing"})
    Page<Booking> findByReceiverIdAndStatus(Long receiverId, BookingStatus status, Pageable pageable);

    long countByProviderIdAndStatus(Long providerId, BookingStatus status);

    long countByProviderId(Long providerId);

    long countByStatus(BookingStatus status);

    boolean existsByListingId(Long listingId);
}
