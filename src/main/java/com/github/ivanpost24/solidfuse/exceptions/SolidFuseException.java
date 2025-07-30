package com.github.ivanpost24.solidfuse.exceptions;

import java.io.IOException;

/**
 * Base class for all (checked) exceptions defined by Solid-FUSE.
 */
public class SolidFuseException extends IOException {

    public SolidFuseException() {
        super();
    }

    public SolidFuseException(String message) {
        super(message);
    }

    public SolidFuseException(Throwable cause) {
        super(cause);
    }

    public SolidFuseException(String message, Throwable cause) {
        super(message, cause);
    }

}
