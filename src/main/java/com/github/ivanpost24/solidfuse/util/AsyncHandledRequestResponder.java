package com.github.ivanpost24.solidfuse.util;

import com.github.ivanpost24.solidfuse.web.HttpException;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;

public final class AsyncHandledRequestResponder {

    private static final Logger log = LogManager.getLogger(AsyncHandledRequestResponder.class);

    @FunctionalInterface
    public interface ServletResponseConsumer {

        void accept(HttpServletRequest request, HttpServletResponse response) throws Exception;
    }

    public static void run(AsyncContext asyncContext, ServletResponseConsumer consumer) {
        HttpServletRequest request = (HttpServletRequest) asyncContext.getRequest();
        HttpServletResponse response = (HttpServletResponse) asyncContext.getResponse();
        try {
            consumer.accept(request, response);
        } catch (HttpException e) {
            try {
                log.error("An error occurred while responding to {}", request.getRequestURI(), e);
                response.sendError(e.getStatusCode(), e.getMessage());
            } catch (IOException e1) {
                log.error("An error occurred while handling the previous error", e1);
                throw new UncheckedIOException(e1);
            }
        } catch (Throwable e) {
            log.error("An error occurred while responding to {}", request.getRequestURI(), e);
            try {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, e.getMessage());
            } catch (IOException e1) {
                log.error("An error occurred while handling the previous error", e1);
                throw new UncheckedIOException(e1);
            }
        } finally {
            asyncContext.complete();
        }
    }

    private AsyncHandledRequestResponder() {
        throw new UnsupportedOperationException("Creating instances of AsyncHandledRequestResponder is not allowed");
    }

}
