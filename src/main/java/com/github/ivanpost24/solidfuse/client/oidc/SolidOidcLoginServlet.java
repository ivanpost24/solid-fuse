package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.util.AsyncHandledRequestResponder;
import com.github.ivanpost24.solidfuse.web.HttpException;
import jakarta.servlet.AsyncContext;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.net.URISyntaxException;

@WebServlet(asyncSupported = true)
public final class SolidOidcLoginServlet extends HttpServlet {

    private static final Logger log = LogManager.getLogger(SolidOidcLoginServlet.class);
    private final SolidOidcAuthenticator authenticator;

    public SolidOidcLoginServlet(SolidOidcAuthenticator authenticator) {
        this.authenticator = authenticator;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) {
        final AsyncContext asyncContext = req.startAsync();
        authenticator.getExecutorService().submit(() -> AsyncHandledRequestResponder.run(asyncContext,
                        (request, response) -> {
                            try {
                                final URI authenticationUri;

                                final String issuerString = request.getParameter("issuer");
                                if (issuerString == null) {
                                    final String webIdString = request.getParameter("webid");
                                    if (webIdString == null) {
                                        throw new HttpException(HttpServletResponse.SC_BAD_REQUEST,
                                                "Neither Web ID or issuer URI provided");
                                    }

                                    final URI webIdUri;
                                    try {
                                        webIdUri = new URI(webIdString);
                                    } catch (URISyntaxException e) {
                                        throw new HttpException(HttpServletResponse.SC_BAD_REQUEST,
                                                "Invalid Web ID URI: " + webIdString);
                                    }
                                    authenticationUri = authenticator.getAuthorizationUriDereferencingWebId(webIdUri);
                                } else {
                                    final URI issuerUri;
                                    try {
                                        issuerUri = new URI(issuerString);
                                    } catch (URISyntaxException e) {
                                        throw new HttpException(HttpServletResponse.SC_BAD_REQUEST,
                                                "Invalid issuer URI: " + issuerString);
                                    }

                                    authenticationUri = authenticator.getAuthorizationUri(issuerUri);
                                }

                                String authenticationUrl = response.encodeRedirectURL(authenticationUri.toString());
                                log.debug("Redirecting to authentication URL: " + authenticationUrl);
                                response.sendRedirect(authenticationUrl);
                                log.debug("Committed redirection to authentication URL: " + authenticationUrl);
                            } catch (Throwable e) {
                                authenticator.onAuthenticationError(e);
                                throw e;
                            }
                        }));
    }

}
