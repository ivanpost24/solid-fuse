package com.github.ivanpost24.solidfuse.exceptions;

public class LocalizedStringParseException extends ParseException {

    public LocalizedStringParseException() {
    }

    public LocalizedStringParseException(String message) {
        super(message);
    }

    public LocalizedStringParseException(Throwable cause) {
        super(cause);
    }

    public LocalizedStringParseException(String message, Throwable cause) {
        super(message, cause);
    }

}
