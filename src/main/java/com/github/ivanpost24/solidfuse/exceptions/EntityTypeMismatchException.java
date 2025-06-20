package com.github.ivanpost24.solidfuse.exceptions;

/**
 * The provided value corresponds to a FUSE entity of an incorrect type.
 */
public class EntityTypeMismatchException extends SolidFuseException {

    public EntityTypeMismatchException() {
    }

    public EntityTypeMismatchException(String message) {
        super(message);
    }

    public EntityTypeMismatchException(Throwable cause) {
        super(cause);
    }

    public EntityTypeMismatchException(String message, Throwable cause) {
        super(message, cause);
    }

}
