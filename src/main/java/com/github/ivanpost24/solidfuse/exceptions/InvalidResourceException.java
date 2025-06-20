package com.github.ivanpost24.solidfuse.exceptions;

/**
 * The Solid resource is invalid.
 */
public class InvalidResourceException extends SolidFuseException {

    public InvalidResourceException() {
        super();
    }

    public InvalidResourceException(String message) {
        super(message);
    }

    public InvalidResourceException(Throwable cause) {
        super(cause);
    }

    public InvalidResourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
