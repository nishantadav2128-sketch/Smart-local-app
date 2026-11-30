package com.smartlocalservice.auth.service;

import com.smartlocalservice.auth.domain.OtpPurpose;
import com.smartlocalservice.auth.domain.OtpStatus;
import com.smartlocalservice.auth.domain.OtpVerification;
import com.smartlocalservice.auth.repository.OtpVerificationRepository;
import com.smartlocalservice.common.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OtpServiceTest {

    private final OtpVerificationRepository repository = mock(OtpVerificationRepository.class);
    private OtpService otpService;

    private static final String EMAIL = "user@test.com";
    private static final OtpPurpose PURPOSE = OtpPurpose.REGISTER;

    static String sha256Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private OtpVerification unusedRecord(String plainOtp) {
        OtpVerification record = new OtpVerification();
        record.setEmail(EMAIL);
        record.setOtpHash(sha256Hex(plainOtp));
        record.setPurpose(PURPOSE);
        record.setStatus(OtpStatus.UNUSED);
        record.setExpiresAt(Instant.now().plusSeconds(600));
        record.setCreatedAt(Instant.now());
        record.setAttemptCount(0);
        return record;
    }

    @BeforeEach
    void setUp() {
        otpService = new OtpService(repository);
    }

    @Test
    void issueGeneratesSixDigitCodeAndStoresHash() {
        when(repository.findByEmailAndPurposeAndStatus(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(List.of());
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.empty());

        String code = otpService.issue(EMAIL, PURPOSE);

        assertThat(code).matches("\\d{6}");
        ArgumentCaptor<OtpVerification> captor = ArgumentCaptor.forClass(OtpVerification.class);
        verify(repository).save(captor.capture());
        OtpVerification saved = captor.getValue();
        assertThat(saved.getOtpHash()).isEqualTo(sha256Hex(code));
        assertThat(saved.getStatus()).isEqualTo(OtpStatus.UNUSED);
        assertThat(saved.getAttemptCount()).isZero();
        assertThat(saved.getExpiresAt()).isAfter(Instant.now().plusSeconds(540));
    }

    @Test
    void issueInvalidatesStaleUnusedCodes() {
        OtpVerification stale = new OtpVerification();
        stale.setStatus(OtpStatus.UNUSED);
        when(repository.findByEmailAndPurposeAndStatus(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(List.of(stale));
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.empty());

        otpService.issue(EMAIL, PURPOSE);

        assertThat(stale.getStatus()).isEqualTo(OtpStatus.EXPIRED);
    }

    @Test
    void issueWithinCooldownIsRejected() {
        OtpVerification recent = unusedRecord("123456");
        recent.setCreatedAt(Instant.now().minusSeconds(10)); // inside 60 s window
        when(repository.findFirstByEmailAndPurposeOrderByCreatedAtDesc(EMAIL, PURPOSE))
                .thenReturn(Optional.of(recent));

        assertThatThrownBy(() -> otpService.issue(EMAIL, PURPOSE))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("60");
        verify(repository, never()).save(any());
    }

    @Test
    void verifyCorrectCodeMarksVerified() {
        OtpVerification record = unusedRecord("654321");
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.of(record));

        OtpVerification result = otpService.verify(EMAIL, PURPOSE, "654321");

        assertThat(result.getStatus()).isEqualTo(OtpStatus.VERIFIED);
    }

    @Test
    void verifyExpiredCodeThrowsAndMarksExpired() {
        OtpVerification record = unusedRecord("654321");
        record.setExpiresAt(Instant.now().minusSeconds(1));
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.of(record));

        assertThatThrownBy(() -> otpService.verify(EMAIL, PURPOSE, "654321"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expired");
        assertThat(record.getStatus()).isEqualTo(OtpStatus.EXPIRED);
    }

    @Test
    void verifyWrongCodeIncrementsAttempts() {
        OtpVerification record = unusedRecord("654321");
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.of(record));

        assertThatThrownBy(() -> otpService.verify(EMAIL, PURPOSE, "000000"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Incorrect");
        assertThat(record.getAttemptCount()).isEqualTo(1);
        assertThat(record.getStatus()).isEqualTo(OtpStatus.UNUSED);
    }

    @Test
    void fifthWrongAttemptLocksTheCode() {
        OtpVerification record = unusedRecord("654321");
        record.setAttemptCount(4);
        when(repository.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(EMAIL, PURPOSE, OtpStatus.UNUSED))
                .thenReturn(Optional.of(record));

        assertThatThrownBy(() -> otpService.verify(EMAIL, PURPOSE, "000000"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Too many");
        assertThat(record.getStatus()).isEqualTo(OtpStatus.EXPIRED);
    }

    @Test
    void markConsumedSetsConsumedStatus() {
        OtpVerification record = unusedRecord("654321");
        record.setStatus(OtpStatus.VERIFIED);

        otpService.markConsumed(record);

        // Status flips in-memory; JPA dirty-checking persists it inside @Transactional.
        assertThat(record.getStatus()).isEqualTo(OtpStatus.CONSUMED);
        assertThat(record.getConsumedAt()).isNotNull();
    }
}
