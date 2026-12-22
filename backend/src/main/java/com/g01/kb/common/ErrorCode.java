package com.g01.kb.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 错误码规范：4 位，首位区分大类
 * 1xxx 通用  2xxx 认证权限  3xxx 参数校验  4xxx 业务  5xxx 系统
 * <p>
 * 每个错误码同时映射到标准 HTTP 状态码，避免所有失败都返回 HTTP 200。
 */
@Getter
public enum ErrorCode {

    SUCCESS(1000, "成功", HttpStatus.OK),
    BAD_REQUEST(1001, "请求错误", HttpStatus.BAD_REQUEST),
    METHOD_NOT_ALLOWED(1002, "请求方法不支持", HttpStatus.METHOD_NOT_ALLOWED),
    UNSUPPORTED_MEDIA_TYPE(1003, "不支持的媒体类型", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    NOT_FOUND(1004, "资源不存在", HttpStatus.NOT_FOUND),

    UNAUTHORIZED(2001, "未登录或 Token 无效", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(2003, "无权限访问", HttpStatus.FORBIDDEN),

    PARAM_ERROR(3001, "参数校验失败", HttpStatus.BAD_REQUEST),
    DUPLICATE_SUBMIT(3002, "请勿重复提交", HttpStatus.CONFLICT),
    PAYLOAD_TOO_LARGE(3003, "上传内容超过大小限制", HttpStatus.PAYLOAD_TOO_LARGE),

    BUSINESS_ERROR(4001, "业务处理失败", HttpStatus.UNPROCESSABLE_ENTITY),
    ILLEGAL_STATE_TRANSITION(4002, "非法的状态流转", HttpStatus.CONFLICT),
    NO_EVIDENCE(4003, "知识库中未检索到依据，已转人工", HttpStatus.UNPROCESSABLE_ENTITY),
    DUPLICATE_DOCUMENT(4004, "资料已存在", HttpStatus.CONFLICT),

    SYSTEM_ERROR(5000, "系统异常", HttpStatus.INTERNAL_SERVER_ERROR);

    private final Integer code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(Integer code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    /**
     * 业务码 → HTTP 状态码；未知业务码按系统异常处理，返回 500。
     */
    public static HttpStatus httpStatusOf(Integer code) {
        if (code != null) {
            for (ErrorCode errorCode : values()) {
                if (errorCode.code.equals(code)) {
                    return errorCode.httpStatus;
                }
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }
}
