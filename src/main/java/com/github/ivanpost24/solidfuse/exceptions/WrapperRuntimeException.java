package com.github.ivanpost24.solidfuse.exceptions;

/**
 * <p>An unchecked exception which wraps other exceptions.</p>
 *
 * <p>This is useful in contexts where certain checked exceptions are prohibited, such as when implementing a functional
 * interface which has an inappropriate {@code throws} clause.</p>
 */
public class WrapperRuntimeException extends RuntimeException {

    private final Exception wrappedException;

    public WrapperRuntimeException(Exception e) {
        super(e.getLocalizedMessage(), e);
        this.wrappedException = e;
    }

    public Exception unwrap() {
        return wrappedException;
    }

}
