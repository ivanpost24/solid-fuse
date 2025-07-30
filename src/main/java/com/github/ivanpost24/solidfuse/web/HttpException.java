package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseNetworkException;

/**
 * An exception which contains data from an HTTP response.
 */
public class HttpException extends SolidFuseNetworkException {

    private final int statusCode;

    public HttpException(int statusCode, String message, Throwable cause) {
        super(String.format("%d: %s", statusCode, message), cause);
        this.statusCode = statusCode;
    }

    public HttpException(int statusCode, String message) {
        this(statusCode, message, null);
    }

    public HttpException(int statusCode) {
        this(statusCode, null, null);
    }

    public int getStatusCode() {
        return statusCode;
    }

}
