package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.exceptions.PermissionDeniedException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseNetworkException;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.util.component.AbstractLifeCycle;

import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public final class SolidOidcAuthenticatedRequestService extends AbstractLifeCycle {

    private final SolidOidcAuthenticator authenticator;
    private final URI oidcIssuer;
    private final URI webId;

    private volatile CompletableFuture<SolidOidcAuthenticatedSession> sessionFuture;

    private SolidOidcAuthenticatedRequestService(SolidOidcAuthenticator authenticator, URI oidcIssuer, URI webId) {

        this.authenticator = authenticator;
        this.oidcIssuer = oidcIssuer;
        this.webId = webId;
    }

    public static SolidOidcAuthenticatedRequestService forOidcIssuer(URI oidcIssuer, SolidOidcAuthenticator authenticator) {
        return new SolidOidcAuthenticatedRequestService(authenticator, oidcIssuer, null);
    }

    public static SolidOidcAuthenticatedRequestService forWebId(URI webId, SolidOidcAuthenticator authenticator) {
        return new SolidOidcAuthenticatedRequestService(authenticator, null, webId);
    }

    @Override
    protected void doStart() throws Exception {
        super.doStart();

        if (oidcIssuer == null) {
            if (webId == null) {
                throw new IllegalStateException("neither OIDC issuer nor web ID available");
            }

            sessionFuture = authenticator.startAuthenticatedSessionWithWebId(webId).toCompletableFuture();
        } else {
            sessionFuture = authenticator.startAuthenticatedSessionWithOidcIssuer(oidcIssuer).toCompletableFuture();
        }
    }

    public Request secureRequest(Request request) throws SolidFuseException {
        if (sessionFuture.isDone()) {
            try {
                return sessionFuture.get().secureRequest(request);
            } catch (InterruptedException e) {
                throw new SolidFuseNetworkException(e);
            } catch (ExecutionException e) {
                if (e.getCause() instanceof SolidFuseException solidFuseException) {
                    throw solidFuseException;
                } else {
                    throw new SolidFuseNetworkException(e.getCause());
                }
            }
        } else {
            throw new PermissionDeniedException("User has not finished authenticating");
        }
    }
}
