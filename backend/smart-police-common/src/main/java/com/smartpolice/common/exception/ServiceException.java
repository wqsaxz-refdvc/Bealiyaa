package com.smartpolice.common.exception;

import com.smartpolice.common.result.ResultCode;
import lombok.Getter;

/**
 * 业务异常。抛出后由 {@code GlobalExceptionHandler} 统一转换为 HTTP 响应。
 */
@Getter
public class ServiceException extends RuntimeException {

    private final int code;

    public ServiceException(String message) {
        super(message);
        this.code = ResultCode.BAD_REQUEST.getCode();
    }

    public ServiceException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    public ServiceException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    public ServiceException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static ServiceException badRequest(String message) {
        return new ServiceException(ResultCode.BAD_REQUEST, message);
    }

    public static ServiceException notFound(String message) {
        return new ServiceException(ResultCode.DATA_NOT_FOUND, message);
    }

    public static ServiceException forbidden(String message) {
        return new ServiceException(ResultCode.FORBIDDEN, message);
    }

    public static ServiceException conflict(String message) {
        return new ServiceException(ResultCode.CONFLICT, message);
    }
}
