package com.github.ivanpost24.solidfuse.exceptions;

public class ParseException extends SolidFuseException {

    public ParseException() {
    }

    public ParseException(String message) {
        super(message);
    }

    public ParseException(Throwable cause) {
        super(cause);
    }

    public ParseException(String message, Throwable cause) {
        super(message, cause);
    }

}
