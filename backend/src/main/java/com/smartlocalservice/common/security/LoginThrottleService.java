package com.smartlocalservice.common.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory login throttle: 5 failures -> 15 min lock (lld.md §6.1). */
@Service
public class LoginThrottleService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private record FailureState(int count, Instant lockedUntil) {
    }

    private final Map<String, FailureState> states = new ConcurrentHashMap<>();

    public boolean isLocked(String key) {
        FailureState state = states.get(key.toLowerCase());
        if (state == null || state.lockedUntil() == null) {
            return false;
        }
        if (Instant.now().isBefore(state.lockedUntil())) {
            return true;
        }
        states.remove(key.toLowerCase());
        return false;
    }

    public void onFailure(String key) {
        String k = key.toLowerCase();
        states.merge(k, new FailureState(1, null), (oldState, newState) -> {
            int count = oldState.count() + 1;
            if (count >= MAX_FAILURES) {
                return new FailureState(count, Instant.now().plus(LOCK_DURATION));
            }
            return new FailureState(count, oldState.lockedUntil());
        });
    }

    public void onSuccess(String key) {
        states.remove(key.toLowerCase());
    }

    @Scheduled(fixedDelay = 300000) // every 5 minutes
    public void cleanup() {
        Instant now = Instant.now();
        states.entrySet().removeIf(entry -> {
            FailureState state = entry.getValue();
            return state.lockedUntil() != null && now.isAfter(state.lockedUntil());
        });
    }
}
