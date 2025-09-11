package com.github.ivanpost24.solidfuse.exceptions;

/**
 * Something went wrong when trying to generate something to prove the user's identity.
 */
public class IdentityProofException extends SolidFuseException {

    public IdentityProofException() {
    }

    public IdentityProofException(String message) {
        super(message);
    }

    public IdentityProofException(Throwable cause) {
        super(cause);
    }

    public IdentityProofException(String message, Throwable cause) {
        super(message, cause);
    }

}
