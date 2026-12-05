package com.example.demo.common;

import org.springframework.http.HttpStatus;

/** Business error whose message is safe to show to the client. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }

    public static ApiException badRequest(String msg) { return new ApiException(HttpStatus.BAD_REQUEST, msg); }
    public static ApiException notFound(String msg) { return new ApiException(HttpStatus.NOT_FOUND, msg); }
    public static ApiException forbidden() { return new ApiException(HttpStatus.FORBIDDEN, "Access denied"); }
    public static ApiException unauthorized() { return new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required"); }
    public static ApiException conflict(String msg) { return new ApiException(HttpStatus.CONFLICT, msg); }
    public static ApiException unavailable(String msg) { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, msg); }
}
