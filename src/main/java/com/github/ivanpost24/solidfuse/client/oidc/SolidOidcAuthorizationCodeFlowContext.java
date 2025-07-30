package com.github.ivanpost24.solidfuse.client.oidc;

import com.nimbusds.oauth2.sdk.pkce.CodeVerifier;
import com.nimbusds.openid.connect.sdk.AuthenticationRequest;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientInformation;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientMetadata;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class SolidOidcAuthorizationCodeFlowContext implements AutoCloseable {

    private final OIDCClientMetadata clientMetadata;
    private final OIDCClientInformation clientRegistrationInfo;
    private final OIDCProviderMetadata oidcProviderMetadata;
    private final AuthenticationRequest authenticationRequest;
    private final CodeVerifier codeVerifier;

    private final List<Consumer<SolidOidcAuthorizationCodeFlowContext>> completionCallbacks = new ArrayList<>();
    private boolean isComplete = false;

    public SolidOidcAuthorizationCodeFlowContext(OIDCClientMetadata clientMetadata,
                                                 OIDCClientInformation clientRegistrationInfo,
                                                 OIDCProviderMetadata oidcProviderMetadata,
                                                 AuthenticationRequest authenticationRequest,
                                                 CodeVerifier codeVerifier) {
        this.clientMetadata = clientMetadata;
        this.clientRegistrationInfo = clientRegistrationInfo;
        this.oidcProviderMetadata = oidcProviderMetadata;
        this.authenticationRequest = authenticationRequest;
        this.codeVerifier = codeVerifier;
    }

    public OIDCClientMetadata getClientMetadata() {
        return clientMetadata;
    }

    public OIDCClientInformation getClientRegistrationInfo() {
        return clientRegistrationInfo;
    }

    public OIDCProviderMetadata getProviderMetadata() {
        return oidcProviderMetadata;
    }

    public AuthenticationRequest getAuthenticationRequest() {
        return authenticationRequest;
    }

    public CodeVerifier getCodeVerifier() {
        return codeVerifier;
    }

    public void addCompletionCallback(Consumer<SolidOidcAuthorizationCodeFlowContext> callback) {
        completionCallbacks.add(callback);
    }

    public void removeCompletionCallback(Consumer<SolidOidcAuthorizationCodeFlowContext> callback) {
        completionCallbacks.remove(callback);
    }

    /**
     * {@inheritDoc}
     *
     * <p>This method is an alias for {@link #complete()}.</p>
     *
     * @see #complete()
     */
    @Override
    public void close() {
        complete();
    }

    /**
     * Complete the Solid-OIDC Authorization Code flow and synchronously call any callbacks added with
     * {@link #addCompletionCallback(Consumer)}.
     */
    public void complete() {
        if (!isComplete) {
            isComplete = true;
            completionCallbacks.forEach(callback -> callback.accept(this));
        }
    }

}
