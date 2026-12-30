package com.interview.exception;

import org.springframework.http.HttpStatus;

/**
 * 可安全返回给前端的业务异常。
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
