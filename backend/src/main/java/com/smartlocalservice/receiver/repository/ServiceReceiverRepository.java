package com.smartlocalservice.receiver.repository;

import com.smartlocalservice.receiver.domain.ServiceReceiver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ServiceReceiverRepository extends JpaRepository<ServiceReceiver, Long> {

    Optional<ServiceReceiver> findByUserId(Long userId);

    @Modifying
    @Query("UPDATE ServiceReceiver sr SET sr.servicesReceivedCount = sr.servicesReceivedCount + 1 WHERE sr.id = :receiverId")
    void incrementServicesReceivedCount(@Param("receiverId") Long receiverId);
}
