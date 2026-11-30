package com.smartlocalservice.auth.service;

import com.smartlocalservice.auth.domain.OtpPurpose;
import com.smartlocalservice.auth.domain.OtpStatus;
import com.smartlocalservice.auth.domain.OtpVerification;
import com.smartlocalservice.auth.repository.OtpVerificationRepository;
import com.smartlocalservice.common.error.BusinessException;
import com.smartlocalservice.common.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/**
 * OTP rules per lld.md §6.3: 6 SecureRandom digits, SHA-256 at rest,
 * 10-minute TTL, single-use, max 5 attempts, 60 s resend cooldown,
 * prior UNUSED codes invalidated on new issue.
 */
@Service
public class OtpService {

    private static final Duration TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final OtpVerificationRepository repository;
    private final SecureRandom secureRandom = new SecureRandom();

    public OtpService(OtpVerificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public String issue(String email, OtpPurpose purpose) {
        repository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose).ifPresent(latest -> {
            if (latest.getCreatedAt() != null
                    && latest.getCreatedAt().isAfter(Instant.now().minus(RESEND_COOLDOWN))) {
                throw new BusinessException(ErrorCode.OTP_RESEND_COOLDOWN,
                        "Please wait 60 seconds before requesting a new code");
            }
        });

        // invalidate previous UNUSED codes for this email+purpose
        for (OtpVerification stale : repository.findByEmailAndPurposeAndStatus(email, purpose, OtpStatus.UNUSED)) {
            stale.setStatus(OtpStatus.EXPIRED);
            repository.save(stale);
        }

        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        OtpVerification otp = new OtpVerification();
        otp.setEmail(email);
        otp.setOtpHash(sha256Hex(code));
        otp.setPurpose(purpose);
        otp.setStatus(OtpStatus.UNUSED);
        otp.setExpiresAt(Instant.now().plus(TTL));
        otp.setAttemptCount(0);
        repository.save(otp);
        return code;
    }

    /** Get OTP record by email and purpose (for resetting password when OTP already verified). */
    @Transactional(readOnly = true)
    public OtpVerification getOtpRecord(String email, OtpPurpose purpose) {
        return repository
                .findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
                .orElseThrow(() -> new BusinessException(ErrorCode.OTP_INVALID, "Invalid or already used code"));
    }

    /** Verifies and marks VERIFIED; caller decides follow-up (activate user / reset password). */
    @Transactional
    public OtpVerification verify(String email, OtpPurpose purpose, String otp) {
        // Accept both UNUSED (first-time verification) and VERIFIED (re-verification from reset flow)
        OtpVerification unusedRecord = repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(email, purpose, OtpStatus.UNUSED)
                .orElse(null);
        OtpVerification verifiedRecord = repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(email, purpose, OtpStatus.VERIFIED)
                .orElse(null);

        // Pick the most recent record among UNUSED and VERIFIED
        OtpVerification record = unusedRecord != null ? unusedRecord : verifiedRecord;
        if (record == null) {
            throw new BusinessException(ErrorCode.OTP_INVALID, "Invalid or already used code");
        }

        if (Instant.now().isAfter(record.getExpiresAt())) {
            record.setStatus(OtpStatus.EXPIRED);
            repository.save(record);
            throw new BusinessException(ErrorCode.OTP_EXPIRED, "Code has expired; request a new one");
        }

        if (!MessageDigest.isEqual(sha256Hex(otp).getBytes(StandardCharsets.UTF_8), record.getOtpHash().getBytes(StandardCharsets.UTF_8))) {
            int attempts = record.getAttemptCount() + 1;
            record.setAttemptCount(attempts);
            if (attempts >= MAX_ATTEMPTS) {
                record.setStatus(OtpStatus.EXPIRED);
                repository.save(record);
                throw new BusinessException(ErrorCode.OTP_TOO_MANY_ATTEMPTS,
                        "Too many incorrect attempts; request a new code");
            }
            throw new BusinessException(ErrorCode.OTP_INVALID, "Incorrect code");
        }

        record.setStatus(OtpStatus.VERIFIED);
        return record;
    }

    @Transactional
    public void markConsumed(OtpVerification record) {
        record.setStatus(OtpStatus.CONSUMED);
        record.setConsumedAt(Instant.now());
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
