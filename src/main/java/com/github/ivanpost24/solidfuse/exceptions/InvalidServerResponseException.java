package com.github.ivanpost24.solidfuse.exceptions;

public class InvalidServerResponseException extends SolidFuseNetworkException {

    public InvalidServerResponseException() {}

    public InvalidServerResponseException(String message) {
        super(message);
    }

    public InvalidServerResponseException(Throwable cause) {
        super(cause);
    }

    public InvalidServerResponseException(String message, Throwable cause) {
        super(message, cause);
    }

}
