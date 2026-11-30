package com.smartlocalservice.common.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginThrottleServiceTest {

    private LoginThrottleService throttle;

    @BeforeEach
    void setUp() {
        throttle = new LoginThrottleService();
    }

    @Test
    void notLockedInitially() {
        assertThat(throttle.isLocked("user@test.com")).isFalse();
    }

    @Test
    void locksAfterFiveConsecutiveFailures() {
        for (int i = 0; i < 4; i++) {
            throttle.onFailure("user@test.com");
            assertThat(throttle.isLocked("user@test.com")).isFalse();
        }
        throttle.onFailure("user@test.com");
        assertThat(throttle.isLocked("user@test.com")).isTrue();
    }

    @Test
    void successfulLoginClearsFailureCount() {
        for (int i = 0; i < 4; i++) {
            throttle.onFailure("user@test.com");
        }
        throttle.onSuccess("user@test.com");
        for (int i = 0; i < 4; i++) {
            throttle.onFailure("user@test.com");
        }
        assertThat(throttle.isLocked("user@test.com")).isFalse();
    }

    @Test
    void keysAreIndependent() {
        for (int i = 0; i < 5; i++) {
            throttle.onFailure("a@test.com");
        }
        assertThat(throttle.isLocked("b@test.com")).isFalse();
    }
}
