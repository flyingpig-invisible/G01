package com.g01.kb.common;

import lombok.Getter;

/**
 * 业务异常：可预期的失败，返回业务错误码
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(String message) {
        this(ErrorCode.BUSINESS_ERROR.getCode(), message);
    }

    public BusinessException(ErrorCode errorCode) {
        this(errorCode.getCode(), errorCode.getMessage());
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}