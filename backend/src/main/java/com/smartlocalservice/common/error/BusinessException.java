package com.smartlocalservice.common.error;

public class BusinessException extends RuntimeException {

    private final ErrorCode code;

    public BusinessException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(ErrorCode code) {
        this(code, code.name());
    }

    public ErrorCode getCode() {
        return code;
    }
}
