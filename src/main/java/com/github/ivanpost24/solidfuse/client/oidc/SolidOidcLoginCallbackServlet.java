package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.util.AsyncHandledRequestResponder;
import com.nimbusds.openid.connect.sdk.AuthenticationResponse;
import com.nimbusds.openid.connect.sdk.AuthenticationResponseParser;
import io.mikael.urlbuilder.UrlBuilder;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;

@WebServlet(asyncSupported = true)
public final class SolidOidcLoginCallbackServlet extends HttpServlet {

    private static final Logger log = LogManager.getLogger(SolidOidcLoginCallbackServlet.class);
    private final SolidOidcAuthenticator authenticator;

    public SolidOidcLoginCallbackServlet(SolidOidcAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) {
        final AsyncContext asyncContext = req.startAsync();
        authenticator.getExecutorService().submit(() -> AsyncHandledRequestResponder.run(asyncContext,
                (request, response) -> {
                    try {
                        AuthenticationResponse authResponse =
                                AuthenticationResponseParser.parse(
                                        UrlBuilder.fromUri(URI.create(request.getRequestURI()))
                                                .withQuery(request.getQueryString())
                                                .toUri());
                        authenticator.startAuthenticatedSession(authResponse);

                        response.setStatus(HttpServletResponse.SC_OK);
                        response.getOutputStream().println("Authentication successful! You may now close this site.");
                        response.getOutputStream().flush();
                    } catch (Throwable e) {
                        authenticator.onAuthenticationError(e);
                        throw e;
                    }
                }));
    }

}
