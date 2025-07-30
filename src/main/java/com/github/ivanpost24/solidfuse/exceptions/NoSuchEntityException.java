package com.github.ivanpost24.solidfuse.exceptions;

import com.github.ivanpost24.solidfuse.fuse.FusePath;

import java.net.URI;

/**
 * <p>The FUSE entity was not found on the server.</p>
 *
 * <p>This exception could be thrown due to either a 404 or 410 status code in an HTTP response.</p>
 */
public class NoSuchEntityException extends SolidFuseNetworkException {

    public NoSuchEntityException(FusePath path) {
        super("Resource " + path + " not found");
    }

    public NoSuchEntityException(FusePath path, Throwable cause) {
        super("Resource " + path + " not found", cause);
    }

    public NoSuchEntityException(URI uri) {
        super("Resource located at " + uri + " not found");
    }

    public NoSuchEntityException(URI uri, Throwable cause) {
        super("Resource located at " + uri + " not found", cause);
    }

    public NoSuchEntityException(String message) {
        super(message);
    }

    public NoSuchEntityException(String message, Throwable cause) {
        super(message, cause);
    }

}
