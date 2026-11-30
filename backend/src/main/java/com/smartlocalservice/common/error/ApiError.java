package com.smartlocalservice.common.error;

import java.time.Instant;

public record ApiError(String code, String message, Instant timestamp, String path) {

    public static ApiError of(ErrorCode code, String message, String path) {
        return new ApiError(code.name(), message, Instant.now(), path);
    }
}
