package com.github.ivanpost24.solidfuse.client.oidc;

import com.github.ivanpost24.solidfuse.exceptions.IdentityProofException;
import com.github.ivanpost24.solidfuse.web.HttpException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jwt.JWT;
import com.nimbusds.oauth2.sdk.dpop.DPoPProofFactory;
import com.nimbusds.oauth2.sdk.token.DPoPAccessToken;
import com.nimbusds.oauth2.sdk.token.RefreshToken;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientInformation;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientMetadata;
import com.nimbusds.openid.connect.sdk.token.OIDCTokens;
import com.nimbusds.openid.connect.sdk.validators.IDTokenValidator;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.http.HttpHeader;

import java.net.MalformedURLException;
import java.text.ParseException;
import java.util.Date;
import java.util.Optional;

public class SolidOidcAuthenticatedSession {

    private final OIDCClientMetadata clientMetadata;
    private final OIDCClientInformation clientRegistrationInfo;
    private final OIDCProviderMetadata oidcProviderMetadata;

    private final DPoPProofFactory proofFactory;
    private final JWT idToken;
    private final DPoPAccessToken accessToken;
    private final RefreshToken refreshToken;

    SolidOidcAuthenticatedSession(OIDCClientMetadata clientMetadata,
                                  OIDCClientInformation clientRegistrationInfo,
                                  OIDCProviderMetadata oidcProviderMetadata,
                                  DPoPProofFactory proofFactory,
                                  OIDCTokens tokens) throws HttpException {
        this.clientMetadata = clientMetadata;
        this.clientRegistrationInfo = clientRegistrationInfo;
        this.oidcProviderMetadata = oidcProviderMetadata;
        this.proofFactory = proofFactory;

        this.idToken = tokens.getIDToken();
        this.accessToken = tokens.getDPoPAccessToken();
        this.refreshToken = tokens.getRefreshToken();

        validateIDToken();

        if (this.accessToken == null) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The access token provided by the Authentication Server is not DPoP sender-constrained");
        }
    }

    public OIDCClientInformation getClientRegistrationInfo() {
        return clientRegistrationInfo;
    }

    public OIDCProviderMetadata getOidcProviderMetadata() {
        return oidcProviderMetadata;
    }

    public DPoPProofFactory getProofFactory() {
        return proofFactory;
    }

    public JWT getIdToken() {
        return idToken;
    }

    public DPoPAccessToken getAccessToken() {
        return accessToken;
    }

    public Optional<RefreshToken> getRefreshToken() {
        return Optional.ofNullable(refreshToken);
    }

    public boolean hasIdTokenExpired() {
        try {
            return idToken.getJWTClaimsSet().getExpirationTime().before(new Date());
        } catch (ParseException e) {
            return true;
        }
    }

    public Request secureRequest(Request request) throws IdentityProofException {
        final JWT proof;
        try {
            proof = proofFactory.createDPoPJWT(request.getMethod(), request.getURI());
        } catch (JOSEException e) {
            throw new IdentityProofException("Error when trying to generate a DPoP proof for the user's identity", e);
        }
        return request.headers(headers -> {
            headers.put(HttpHeader.AUTHORIZATION, accessToken.toAuthorizationHeader());
            headers.put("DPoP", proof.serialize());
        });
    }

    private void validateIDToken() throws HttpException {
        final IDTokenValidator idTokenValidator = getIdTokenValidator();
        try {
            idTokenValidator.validate(this.idToken, null);
        } catch (BadJOSEException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "ID token provided by the Authentication Server was invalid", e);
        } catch (JOSEException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "An internal JOSE exception occurred while validating the ID token", e);
        }
    }

    private IDTokenValidator getIdTokenValidator() throws HttpException {
        final IDTokenValidator idTokenValidator;
        try {
            idTokenValidator = new IDTokenValidator(
                    oidcProviderMetadata.getIssuer(),
                    clientRegistrationInfo.getID(),
                    clientMetadata.getIDTokenJWSAlg(),
                    oidcProviderMetadata.getJWKSetURI().toURL()
            );
        } catch (MalformedURLException e) {
            throw new HttpException(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Invalid JWK set URI " + oidcProviderMetadata.getJWKSetURI(), e);
        }
        return idTokenValidator;
    }

}
