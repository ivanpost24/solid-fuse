package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.client.oidc.dpop.DPoPHelper;
import com.github.ivanpost24.solidfuse.util.Browser;
import com.github.ivanpost24.solidfuse.web.HttpException;
import com.github.ivanpost24.solidfuse.web.Namespace;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.oauth2.sdk.*;
import com.nimbusds.oauth2.sdk.auth.ClientAuthentication;
import com.nimbusds.oauth2.sdk.auth.ClientAuthenticationMethod;
import com.nimbusds.oauth2.sdk.auth.ClientSecretBasic;
import com.nimbusds.oauth2.sdk.client.ClientRegistrationResponse;
import com.nimbusds.oauth2.sdk.dpop.DPoPProofFactory;
import com.nimbusds.oauth2.sdk.http.HTTPRequest;
import com.nimbusds.oauth2.sdk.id.State;
import com.nimbusds.oauth2.sdk.pkce.CodeChallengeMethod;
import com.nimbusds.oauth2.sdk.pkce.CodeVerifier;
import com.nimbusds.openid.connect.sdk.*;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import com.nimbusds.openid.connect.sdk.rp.*;
import com.nimbusds.openid.connect.sdk.token.OIDCTokens;
import io.mikael.urlbuilder.UrlBuilder;
import io.mikael.urlbuilder.util.UrlParameterMultimap;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RiotException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.http.HttpMethod;
import org.eclipse.jetty.server.ServerConnector;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

public class SolidOidcAuthenticator {

    private static final Logger log = LogManager.getLogger(SolidOidcAuthenticator.class);

    private final ServletContextHandler servletContext;
    private final OIDCClientMetadata baseClientMetadata;
    private final HttpClient httpClient;
    private final ExecutorService executorService;

    private final Map<State, SolidOidcAuthorizationCodeFlowContext> authenticationFlows = new ConcurrentHashMap<>();

    private volatile SolidOidcRegistration clientRegistrationInfo = null;
    private volatile CompletableFuture<SolidOidcAuthenticatedSession> sessionFuture;

    public SolidOidcAuthenticator(ServletContextHandler servletContext, OIDCClientMetadata baseClientMetadata, HttpClient httpClient, ExecutorService executorService) {
        this.baseClientMetadata = baseClientMetadata;
        this.httpClient = httpClient;
        this.executorService = executorService;

        this.servletContext = servletContext;
        configure();
    }

    public OIDCClientMetadata getOidcClientMetadata() {
        return baseClientMetadata;
    }

    public HttpClient getHttpClient() {
        return httpClient;
    }

    public ExecutorService getExecutorService() {
        return executorService;
    }

    public void configure() {
        servletContext.addServlet(new SolidOidcLoginServlet(this), "/login");
        servletContext.addServlet(new SolidOidcLoginCallbackServlet(this), "/callback");
        baseClientMetadata.setApplicationType(ApplicationType.NATIVE);
        baseClientMetadata.setDPoPBoundAccessTokens(true);
        baseClientMetadata.setGrantTypes(Set.of(GrantType.AUTHORIZATION_CODE));
        baseClientMetadata.setRedirectionURI(baseClientMetadata.getURI().resolve("/callback"));
        baseClientMetadata.setResponseTypes(Set.of(ResponseType.CODE));
        baseClientMetadata.setScope(Scope.parse("openid"));
        baseClientMetadata.setSubjectType(SubjectType.PUBLIC);
        // FIXME: Instead negotiate with server about token endpoint authentication methods
        baseClientMetadata.setTokenEndpointAuthMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
    }

    public synchronized CompletionStage<SolidOidcAuthenticatedSession> startAuthenticatedSessionWithOidcIssuer(final URI oidcIssuerUri) {
        @SuppressWarnings("resource") final int port = Arrays.stream(servletContext.getServer().getConnectors())
                .flatMap(connector -> {
                    if (connector instanceof ServerConnector serverConnector) {
                        return Stream.of(serverConnector);
                    } else {
                        return Stream.empty();
                    }
                })
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Unable to find ServerConnector"))
                .getPort();
        final URI loginUri = UrlBuilder.fromUri(servletContext.getServer().getURI())
                .withPort(port)
                .withPath("/login")
                .withQuery(UrlParameterMultimap.newMultimap()
                        .add("issuer", oidcIssuerUri.toString()))
                .toUri();

        return startAuthenticatedSession(loginUri);
    }

    public synchronized CompletionStage<SolidOidcAuthenticatedSession> startAuthenticatedSessionWithWebId(final URI webIdUri) {
        @SuppressWarnings("resource") final int port = Arrays.stream(servletContext.getServer().getConnectors())
                .flatMap(connector -> {
                    if (connector instanceof ServerConnector serverConnector) {
                        return Stream.of(serverConnector);
                    } else {
                        return Stream.empty();
                    }
                })
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Unable to find ServerConnector"))
                .getPort();
        final URI loginUri = UrlBuilder.fromUri(servletContext.getServer().getURI())
                .withPort(port)
                .withPath("/login")
                .withQuery(UrlParameterMultimap.newMultimap()
                        .add("webid", webIdUri.toString()))
                .toUri();

        return startAuthenticatedSession(loginUri);
    }

    private synchronized CompletionStage<SolidOidcAuthenticatedSession> startAuthenticatedSession(final URI loginUri) {
        if (sessionFuture != null && !sessionFuture.isDone()) {
            return sessionFuture;
        }
        sessionFuture = new CompletableFuture<>();

        if (!Browser.open(loginUri)) {
            System.out.println("\u0007Please open the following URL in your browser to log in: " + loginUri);
        }

        return sessionFuture;
    }

    URI getAuthorizationUri(URI oidcIssuerUri) throws HttpException {
        final OIDCProviderMetadata oidcProviderMetadata =
                getOidcProviderMetadata(oidcIssuerUri);
        checkOpenIdProviderSupport(oidcProviderMetadata);

        if (clientRegistrationInfo == null || clientRegistrationInfo.clientInformation().getSecret().expired()) {
            clientRegistrationInfo = registerOIDCClient(oidcProviderMetadata);
        }

        CodeVerifier codeVerifier = new CodeVerifier();
        AuthenticationRequest authenticationRequest = new AuthenticationRequest.Builder(
                ResponseType.CODE,
                new Scope("openid"),
                clientRegistrationInfo.clientInformation().getID(),
                clientRegistrationInfo.clientMetadata().getRedirectionURI()
        )
                .endpointURI(oidcProviderMetadata.getAuthorizationEndpointURI())
                .state(new State())
                .codeChallenge(codeVerifier, getCodeChallengeMethod(oidcProviderMetadata))
                .build();

        SolidOidcAuthorizationCodeFlowContext authenticationFlow = new SolidOidcAuthorizationCodeFlowContext(
                clientRegistrationInfo.clientMetadata(),
                clientRegistrationInfo.clientInformation(),
                oidcProviderMetadata,
                authenticationRequest,
                codeVerifier
        );

        addAuthenticationFlow(authenticationFlow);

        return authenticationFlow.getAuthenticationRequest().toURI();
    }

    URI getAuthorizationUriDereferencingWebId(URI webIdUri) throws HttpException {
        return getAuthorizationUri(getOidcProviderUriFromWebId(webIdUri));
    }

    void startAuthenticatedSession(AuthenticationResponse authenticationResponse) throws HttpException {
        if (!authenticationResponse.indicatesSuccess()) {
            ErrorObject errorObject = authenticationResponse.toErrorResponse().getErrorObject();
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    String.format("OIDC Authorization Request returned an error (%d, %s): %s",
                            errorObject.getHTTPStatusCode(),
                            errorObject.getCode(),
                            errorObject.getDescription()));
        }
        AuthenticationSuccessResponse authSuccessResponse = authenticationResponse.toSuccessResponse();

        try (SolidOidcAuthorizationCodeFlowContext authorizationCodeFlowContext =
                     getAuthenticationFlow(authSuccessResponse.getState()).orElseThrow(() ->
                             new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                                     "Did not recognize state parameter from Authorization Code callback"))) {
            AuthorizationCode code = authSuccessResponse.getAuthorizationCode();
            AuthorizationCodeGrant codeGrant = new AuthorizationCodeGrant(code,
                    authorizationCodeFlowContext.getAuthenticationRequest().getRedirectionURI(),
                    authorizationCodeFlowContext.getCodeVerifier());

            ClientAuthentication clientAuthentication = new ClientSecretBasic(
                    authorizationCodeFlowContext.getClientRegistrationInfo().getID(),
                    authorizationCodeFlowContext.getClientRegistrationInfo().getSecret()
            );

            DPoPProofFactory proofFactory =
                    DPoPHelper.createDPoPProofFactory(authorizationCodeFlowContext.getProviderMetadata());

            TokenRequest tokenRequest = new TokenRequest.Builder(
                    authorizationCodeFlowContext.getProviderMetadata().getTokenEndpointURI(),
                    clientAuthentication,
                    codeGrant
            )
                    .build();

            HTTPRequest tokenHttpRequest = tokenRequest.toHTTPRequest();

            SignedJWT proof = proofFactory.createDPoPJWT(
                    tokenHttpRequest.getMethod().name(), tokenHttpRequest.getURI());
            tokenHttpRequest.setDPoP(proof);

            OIDCTokenResponse tokenResponse = OIDCTokenResponse.parse(tokenHttpRequest.send());
            SolidOidcAuthenticatedSession session = getSession(
                    tokenResponse,
                    authorizationCodeFlowContext,
                    proofFactory
            );
            onAuthenticationComplete(session);
        } catch (HttpException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    Optional<SolidOidcAuthorizationCodeFlowContext> getAuthenticationFlow(State state) {
        return Optional.ofNullable(authenticationFlows.get(state));
    }

    void addAuthenticationFlow(SolidOidcAuthorizationCodeFlowContext authenticationFlow) {
        authenticationFlows.put(authenticationFlow.getAuthenticationRequest().getState(), authenticationFlow);
        authenticationFlow.addCompletionCallback(this::removeAuthenticationFlow);
    }

    void removeAuthenticationFlow(SolidOidcAuthorizationCodeFlowContext authenticationFlow) {
        //noinspection resource
        authenticationFlows.remove(authenticationFlow.getAuthenticationRequest().getState());
    }

    synchronized void onAuthenticationComplete(SolidOidcAuthenticatedSession session) {
        if (sessionFuture != null) {
            sessionFuture.complete(session);
        }
    }

    synchronized void onAuthenticationError(Throwable error) {
        if (sessionFuture != null) {
            if (error instanceof HttpException && error.getCause() != null) {
                error = error.getCause();
            }
            sessionFuture.completeExceptionally(error);
        }
    }

    private URI getOidcProviderUriFromWebId(URI webIdUri) throws HttpException {
        ContentResponse webIdResponse;
        try {
            webIdResponse = httpClient.newRequest(webIdUri)
                    .method(HttpMethod.GET)
                    .accept("text/turtle;charset=UTF-8")
                    .send();
        } catch (InterruptedException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Web ID request interrupted", e);
        } catch (ExecutionException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Web ID request failed: " + e.getCause().getMessage(), e);
        } catch (TimeoutException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Web ID request timed out", e);
        }
        Model webIdModel = ModelFactory.createDefaultModel();
        try {
            RDFDataMgr.read(webIdModel,
                    new ByteArrayInputStream(webIdResponse.getContent()),
                    Lang.TURTLE);
        } catch (RiotException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to parse Web ID document: " + e.getMessage(), e);
        }
        Optional<Node> oidcIssuerNode = webIdModel.getGraph().find(
                        NodeFactory.createURI(webIdUri.toString()),
                        Namespace.solid.getNode("oidcIssuer"),
                        null)
                .nextOptional()
                .map(Triple::getObject);
        if (oidcIssuerNode.isEmpty()) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    String.format("No triple [ <%s> <%s> ?oidcIssuer ] found",
                            webIdUri, Namespace.solid.getString("oidcIssuer")));
        }
        if (!oidcIssuerNode.get().isURI()) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Object of solid:oidcIssuer Web ID document is not a URI");
        }
        try {
            URI issuerUri = new URI(oidcIssuerNode.get().getURI());
            log.debug("Got OIDC Issuer URI {} from user's Web ID document", issuerUri);
            return issuerUri;
        } catch (URISyntaxException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Invalid solid:oidcIssuer URI in Web ID document: " + oidcIssuerNode.get().getURI(), e);
        }
    }

    private OIDCProviderMetadata getOidcProviderMetadata(URI issuerUri) throws HttpException {
        ContentResponse oidcConfigurationResponse;
        try {
            log.debug("Requesting OpenID Provider configuration...");
            oidcConfigurationResponse = httpClient.newRequest(issuerUri)
                    .method(HttpMethod.GET)
                    .path("/.well-known/openid-configuration")
                    .accept("application/json;charset=UTF-8")
                    .send();
        } catch (InterruptedException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "OpenID provider configuration request interrupted", e);
        } catch (ExecutionException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "OpenID provider Web ID request failed: " + e.getCause().getMessage(), e);
        } catch (TimeoutException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Web ID request timed out", e);
        }
        try {
            OIDCProviderMetadata oidcProviderMetadata =
                    OIDCProviderMetadata.parse(oidcConfigurationResponse.getContentAsString());
            log.debug("Got OpenID Provider configuration for {}", issuerUri);
            return oidcProviderMetadata;
        } catch (ParseException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to parse OpenID configuration document: " + e.getMessage(), e);
        }
    }

    private void checkOpenIdProviderSupport(OIDCProviderMetadata openIdProviderConfiguration) throws HttpException {
        if (openIdProviderConfiguration.getScopes() == null) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Supported scopes not listed in OpenID Provider configuration");
        }
        if (!openIdProviderConfiguration.getScopes().contains("openid")) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Scope 'openid' not supported by the OpenID Provider");
        }
        if (openIdProviderConfiguration.getGrantTypes() == null) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Supported grant types not listed in OpenID Provider configuration");
        }
        if (!openIdProviderConfiguration.getGrantTypes().contains(GrantType.AUTHORIZATION_CODE)) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Grant type 'authorization_code' not supported by the OpenID Provider");
        }
        if (openIdProviderConfiguration.getResponseTypes() == null) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Supported response types not listed in OpenID Provider configuration");
        }
        if (!openIdProviderConfiguration.getResponseTypes().contains(ResponseType.CODE)) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Response type 'code' not supported by the OpenID Provider");
        }
        log.debug("OpenID Provider supports required types");
    }

    private SolidOidcRegistration registerOIDCClient(OIDCProviderMetadata oidcProviderMetadata) throws HttpException {
        OIDCClientMetadata clientMetadata = new OIDCClientMetadata(baseClientMetadata);
        clientMetadata.setIDTokenJWSAlg(oidcProviderMetadata.getIDTokenJWSAlgs().stream().findFirst().orElse(JWSAlgorithm.RS256));
        OIDCClientRegistrationRequest registrationRequest = new OIDCClientRegistrationRequest(
                oidcProviderMetadata.getRegistrationEndpointURI(),
                clientMetadata,
                null
        );

        final ClientRegistrationResponse registrationResponse;
        try {
            log.debug("Sending OIDC Client Registration Request {}", registrationRequest.getOIDCClientMetadata());
            registrationResponse = OIDCClientRegistrationResponseParser.parse(registrationRequest.toHTTPRequest().send());
        } catch (IOException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The OIDC Client Registration Request failed", e);
        } catch (ParseException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to parse OIDC Client Registration Request", e);
        }
        if (!registrationResponse.indicatesSuccess()) {
            ErrorObject errorObject = registrationResponse.toErrorResponse().getErrorObject();
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    String.format("OIDC Client Registration Request returned an error (%d, %s): %s",
                            errorObject.getHTTPStatusCode(),
                            errorObject.getCode(),
                            errorObject.getDescription()));
        }

        OIDCClientInformation clientInformation = ((OIDCClientInformationResponse) registrationResponse.toSuccessResponse()).getOIDCClientInformation();
        log.debug("Successfully registered client with information {}", clientInformation.toJSONObject().toJSONString());
        return new SolidOidcRegistration(clientMetadata, clientInformation);
    }

    private CodeChallengeMethod getCodeChallengeMethod(OIDCProviderMetadata oidcProviderMetadata) throws HttpException {
        if (oidcProviderMetadata.getCodeChallengeMethods() == null || oidcProviderMetadata.getCodeChallengeMethods().contains(CodeChallengeMethod.S256)) {
            return CodeChallengeMethod.S256;
        }
        if (oidcProviderMetadata.getCodeChallengeMethods().contains(CodeChallengeMethod.PLAIN)) {
            return CodeChallengeMethod.PLAIN;
        }
        throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "OpenID Provider does not support code challenge methods \"S256\" or \"plain\"");
    }

    private SolidOidcAuthenticatedSession getSession(OIDCTokenResponse tokenResponse,
                                                     SolidOidcAuthorizationCodeFlowContext authorizationCodeFlowContext,
                                                     DPoPProofFactory proofFactory) throws HttpException {
        if (!tokenResponse.indicatesSuccess()) {
            ErrorObject errorObject = tokenResponse.toErrorResponse().getErrorObject();
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    String.format("OIDC Token Request returned an error (%d, %s): %s",
                            errorObject.getHTTPStatusCode(),
                            errorObject.getCode(),
                            errorObject.getDescription()));
        }

        OIDCTokens tokens = tokenResponse.toSuccessResponse().getOIDCTokens();

        return new SolidOidcAuthenticatedSession(
                authorizationCodeFlowContext.getClientMetadata(),
                authorizationCodeFlowContext.getClientRegistrationInfo(),
                authorizationCodeFlowContext.getProviderMetadata(),
                proofFactory,
                tokens
        );
    }

}
