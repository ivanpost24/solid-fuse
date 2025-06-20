package com.github.ivanpost24.solidfuse.exceptions;

import com.github.ivanpost24.solidfuse.fuse.FuseEntity;

import java.net.URI;

/**
 * <p>Permission was denied to perform the desired operation on the provided FUSE entity.</p>
 *
 * <p>This exception could be thrown due to either a 401 or 403 status code in an HTTP response.</p>
 */
public class PermissionDeniedException extends SolidFuseNetworkException {

    public PermissionDeniedException(FuseEntity reference) {
        super("Permission denied to access resource " + reference.getFusePath()
                + " (located at " + reference.getSolidUri() + ")");
    }

    public PermissionDeniedException(FuseEntity reference, Throwable cause) {
        super("Permission denied to access resource " + reference.getFusePath()
                        + " (located at " + reference.getSolidUri() + ")",
                cause);
    }

    public PermissionDeniedException(URI uri) {
        super("Permission denied to access resource " + uri);
    }

    public PermissionDeniedException(URI uri, Throwable cause) {
        super("Permission denied to access resource " + uri, cause);
    }

    public PermissionDeniedException(String message) {
        super(message);
    }

    public PermissionDeniedException(String message, Throwable cause) {
        super(message, cause);
    }

}
