package com.smartlocalservice.common.error;

import org.springframework.http.HttpStatus;

/** Machine-readable error codes + HTTP status (lld.md §9.1/§9.2). */
public enum ErrorCode {
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT),
    INVALID_CATEGORY(HttpStatus.BAD_REQUEST),
    CATEGORY_MISMATCH(HttpStatus.BAD_REQUEST),
    OTP_INVALID(HttpStatus.BAD_REQUEST),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST),
    OTP_TOO_MANY_ATTEMPTS(HttpStatus.BAD_REQUEST),
    OTP_RESEND_COOLDOWN(HttpStatus.TOO_MANY_REQUESTS),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND),
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN),
    ACCOUNT_DISMISSED(HttpStatus.FORBIDDEN),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
    LISTING_NOT_FOUND(HttpStatus.NOT_FOUND),
    PROVIDER_NOT_FOUND(HttpStatus.NOT_FOUND),
    BOOKING_NOT_FOUND(HttpStatus.NOT_FOUND),
    PROVIDER_OUT_OF_RADIUS(HttpStatus.UNPROCESSABLE_ENTITY),
    INVALID_BOOKING_STATE(HttpStatus.CONFLICT),
    BOOKING_NOT_COMPLETED(HttpStatus.CONFLICT),
    RATING_ALREADY_EXISTS(HttpStatus.CONFLICT),
    NOT_OWNER(HttpStatus.FORBIDDEN),
    NOT_PROVIDER_OF_BOOKING(HttpStatus.FORBIDDEN),
    ACCESS_DENIED(HttpStatus.FORBIDDEN),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST),
    FILE_TOO_LARGE(HttpStatus.BAD_REQUEST),
    FILE_CORRUPT(HttpStatus.BAD_REQUEST),
    CANNOT_REPORT_SELF(HttpStatus.BAD_REQUEST),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND),
    LISTING_INACTIVE(HttpStatus.CONFLICT),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus httpStatus;

    ErrorCode(HttpStatus httpStatus) {
        this.httpStatus = httpStatus;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
