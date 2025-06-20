package com.github.ivanpost24.solidfuse.exceptions;

/**
 * Base class for all network-related exceptions defined by Solid-FUSE.
 */
public class SolidFuseNetworkException extends SolidFuseException {

    public SolidFuseNetworkException() {
    }

    public SolidFuseNetworkException(String message) {
        super(message);
    }

    public SolidFuseNetworkException(Throwable cause) {
        super(cause);
    }

    public SolidFuseNetworkException(String message, Throwable cause) {
        super(message, cause);
    }

}
