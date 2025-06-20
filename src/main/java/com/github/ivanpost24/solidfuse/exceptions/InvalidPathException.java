package com.github.ivanpost24.solidfuse.exceptions;

/**
 * The provided {@link String} could not be converted into a {@link com.github.ivanpost24.solidfuse.fuse.FusePath}
 * because the string was invalid.
 */
public class InvalidPathException extends SolidFuseException {

    public InvalidPathException() {
    }

    public InvalidPathException(String message) {
        super(message);
    }

    public InvalidPathException(Throwable cause) {
        super(cause);
    }

    public InvalidPathException(String message, Throwable cause) {
        super(message, cause);
    }

}
