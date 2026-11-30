package com.smartlocalservice.provider.repository;

import com.smartlocalservice.provider.domain.ServiceProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ServiceProviderRepository extends JpaRepository<ServiceProvider, Long> {

    Optional<ServiceProvider> findByUserId(Long userId);

    @Modifying
    @Query("UPDATE ServiceProvider sp SET sp.jobCount = sp.jobCount + 1 WHERE sp.id = :providerId")
    void incrementJobCount(@Param("providerId") Long providerId);
}
