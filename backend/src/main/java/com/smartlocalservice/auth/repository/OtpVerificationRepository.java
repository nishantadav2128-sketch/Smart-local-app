package com.smartlocalservice.auth.repository;

import com.smartlocalservice.auth.domain.OtpPurpose;
import com.smartlocalservice.auth.domain.OtpStatus;
import com.smartlocalservice.auth.domain.OtpVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(
            String email, OtpPurpose purpose, OtpStatus status);

    Optional<OtpVerification> findFirstByEmailAndPurposeOrderByCreatedAtDesc(String email, OtpPurpose purpose);

    List<OtpVerification> findByEmailAndPurposeAndStatus(String email, OtpPurpose purpose, OtpStatus status);
}
