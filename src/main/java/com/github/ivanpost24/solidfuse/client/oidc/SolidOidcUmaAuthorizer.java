package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.exceptions.InvalidServerResponseException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseNetworkException;
import com.github.ivanpost24.solidfuse.web.HttpException;
import com.github.ivanpost24.solidfuse.web.WwwAuthenticateChallenge;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.oauth2.sdk.ParseException;
import com.nimbusds.oauth2.sdk.as.AuthorizationServerMetadata;
import com.nimbusds.oauth2.sdk.token.AccessToken;
import com.nimbusds.oauth2.sdk.token.AccessTokenType;
import com.nimbusds.oauth2.sdk.token.BearerAccessToken;
import com.nimbusds.oauth2.sdk.util.JSONObjectUtils;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import net.minidev.json.JSONObject;
import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.FormRequestContent;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpMethod;
import org.eclipse.jetty.http.HttpStatus;
import org.eclipse.jetty.util.Fields;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.NoSuchElementException;
import java.util.concurrent.*;

public class SolidOidcUmaAuthorizer {

    private static final URI ID_TOKEN_UMA_PROFILE =
            URI.create("http://openid.net/specs/openid-connect-core-1_0.html#IDToken");
    private static final URI UMA_TICKET_GRANT_TYPE = URI.create("urn:ietf:params:oauth:grant-type:uma-ticket");

    private final SolidOidcRegistration registration;
    private final SolidOidcAuthenticatedSession authenticatedSession;

    private final HttpClient httpClient;

    private final Executor executor;

    public SolidOidcUmaAuthorizer(final SolidOidcRegistration oidcIssuerRegistration,
                                  final SolidOidcAuthenticatedSession authenticatedSession,
                                  final HttpClient httpClient,
                                  final Executor executor) {
        this.registration = oidcIssuerRegistration;
        this.authenticatedSession = authenticatedSession;
        this.httpClient = httpClient;
        this.executor = executor;
    }

    public SolidOidcRegistration getRegistration() {
        return registration;
    }

    public Executor getExecutor() {
        return executor;
    }

    public CompletableFuture<SolidOidcUmaAccessSession> obtainRequestingPartyToken(WwwAuthenticateChallenge umaChallenge) {
        final CompletableFuture<SolidOidcUmaAccessSession> future = new CompletableFuture<>();
        executor.execute(() -> {
            try {
                future.complete(executeObtainingRequestingPartyToken(umaChallenge));
            } catch (SolidFuseException e) {
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    private SolidOidcUmaAccessSession executeObtainingRequestingPartyToken(WwwAuthenticateChallenge umaChallenge) throws SolidFuseException {
        final URI authorizationServerUri;
        try {
            authorizationServerUri = new URI(umaChallenge.getParameter("as_uri").getFirst());
        } catch (NoSuchElementException e) {
            throw new InvalidServerResponseException("No parameter as_uri in UMA challenge", e);
        } catch (URISyntaxException e) {
            throw new InvalidServerResponseException(
                    "Invalid authorization server URI: " + umaChallenge.getParameter("as_uri").getFirst(), e);
        }
        final Fields rptRequestFields = new Fields();
        rptRequestFields.add("grant_type", UMA_TICKET_GRANT_TYPE.toString());
        try {
            rptRequestFields.add("ticket", umaChallenge.getParameter("ticket").getFirst());
        } catch (NoSuchElementException e) {
            throw new InvalidServerResponseException("No value for as_uri parameter in UMA challenge", e);
        }
        rptRequestFields.add("claim_token", authenticatedSession.getIdToken().serialize());
        rptRequestFields.add("claim_token_format", ID_TOKEN_UMA_PROFILE.toString());
        final FormRequestContent rptRequestForm = new FormRequestContent(rptRequestFields);

        final UmaAuthorizationServerMetadata umaConfiguration =
                getAuthorizationServerUmaConfiguration(authorizationServerUri);
        checkAuthorizationServerCompatibility(umaConfiguration);
        final ContentResponse umaAccessTokenResponse;
        try {
            umaAccessTokenResponse = authenticatedSession.secureRequest(
                    httpClient.newRequest(umaConfiguration.getTokenEndpointURI())
                            .method(HttpMethod.POST)
                            .path("/token")
                            .body(rptRequestForm))
                    .send();
        } catch (InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        } catch (JOSEException e) {
            throw new SolidFuseException(e);
        }

        try {
            parseAccessToken(umaAccessTokenResponse.getContentAsString());
        } catch (ParseException e) {
            throw new InvalidServerResponseException("Invalid UMA access token", e);
        }
        return null;
    }

    private UmaAuthorizationServerMetadata getAuthorizationServerUmaConfiguration(final URI authorizationServerUri) throws SolidFuseNetworkException {
        final ContentResponse umaConfigurationResponse;
        try {
            umaConfigurationResponse = httpClient.newRequest(authorizationServerUri)
                    .method(HttpMethod.GET)
                    .path("/.well-known/uma-configuration")
                    .accept("application/json;charset=UTF-8")
                    .send();
        } catch (InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        }
        if (umaConfigurationResponse.getStatus() != HttpStatus.OK_200) {
            throw new HttpException(
                    umaConfigurationResponse.getStatus(),
                    "Error in response to Authorization Server UMA metadata request: "
                            + umaConfigurationResponse.getReason());
        }
        try {
            return UmaAuthorizationServerMetadata.parse(umaConfigurationResponse.getContentAsString());
        } catch (ParseException e) {
            throw new InvalidServerResponseException(
                    "Invalid response to Authorization Server UMA metadata request", e);
        }
    }

    private void checkAuthorizationServerCompatibility(final UmaAuthorizationServerMetadata umaConfiguration) throws InvalidServerResponseException {
        if (!umaConfiguration.getUmaProfilesSupported().contains(ID_TOKEN_UMA_PROFILE.toString())) {
            throw new InvalidServerResponseException(
                    "UMA Authorization server does not support OpenID Connect ID token UMA profile");
        }
    }

    private AccessToken parseAccessToken(String umaAccessTokenResponse) throws ParseException {
        return AccessToken.parse(JSONObjectUtils.parse(umaAccessTokenResponse));
    }

}
