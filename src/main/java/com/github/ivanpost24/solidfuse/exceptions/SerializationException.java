package com.github.ivanpost24.solidfuse.exceptions;

public class SerializationException extends SolidFuseException {

    public SerializationException() {
    }

    public SerializationException(String message) {
        super(message);
    }

    public SerializationException(Throwable cause) {
        super(cause);
    }

    public SerializationException(String message, Throwable cause) {
        super(message, cause);
    }

}
