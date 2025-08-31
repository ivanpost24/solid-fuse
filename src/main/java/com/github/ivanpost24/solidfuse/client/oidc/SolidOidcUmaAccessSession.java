package com.github.ivanpost24.solidfuse.client.oidc;

import com.nimbusds.oauth2.sdk.token.AccessToken;
import org.eclipse.jetty.client.Request;

public class SolidOidcUmaAccessSession {

    private final AccessToken accessToken;

    SolidOidcUmaAccessSession(AccessToken accessToken) {
        this.accessToken = accessToken;
    }

    public AccessToken getAccessToken() {
        return accessToken;
    }

    public Request secureRequest(Request request) {
        return request.headers(headers ->
                headers.put("Authorization", accessToken.toAuthorizationHeader()));
    }

}
