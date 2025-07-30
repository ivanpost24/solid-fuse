package com.github.ivanpost24.solidfuse.exceptions;

public class HttpLinkParseException extends ParseException {

    public HttpLinkParseException() {
    }

    public HttpLinkParseException(String message) {
        super(message);
    }

    public HttpLinkParseException(Throwable cause) {
        super(cause);
    }

    public HttpLinkParseException(String message, Throwable cause) {
        super(message, cause);
    }

}
