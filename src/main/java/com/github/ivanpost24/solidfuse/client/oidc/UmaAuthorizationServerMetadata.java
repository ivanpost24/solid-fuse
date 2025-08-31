package com.github.ivanpost24.solidfuse.client.oidc;

import com.nimbusds.oauth2.sdk.ParseException;
import com.nimbusds.oauth2.sdk.as.AuthorizationServerMetadata;
import com.nimbusds.oauth2.sdk.id.Issuer;
import com.nimbusds.oauth2.sdk.util.JSONObjectUtils;
import net.minidev.json.JSONObject;

import java.net.URI;
import java.util.Set;

public class UmaAuthorizationServerMetadata extends AuthorizationServerMetadata {

    private URI claimsInteractionUri;
    private Set<String> umaProfilesSupported;

    public UmaAuthorizationServerMetadata(Issuer issuer) {
        super(issuer);
    }

    public static UmaAuthorizationServerMetadata parse(JSONObject jsonObject) throws ParseException {
        final AuthorizationServerMetadata as = AuthorizationServerMetadata.parse(jsonObject);
        final UmaAuthorizationServerMetadata result = new UmaAuthorizationServerMetadata(as.getIssuer());

        result.setAuthorizationEndpointURI(as.getAuthorizationEndpointURI());
        result.setTokenEndpointURI(as.getTokenEndpointURI());
        result.setRegistrationEndpointURI(as.getRegistrationEndpointURI());
        result.setIntrospectionEndpointURI(as.getIntrospectionEndpointURI());
        result.setRevocationEndpointURI(as.getRevocationEndpointURI());
        //noinspection deprecation
        result.setRequestObjectEndpoint(as.getRequestObjectEndpoint());
        result.setPushedAuthorizationRequestEndpointURI(as.getPushedAuthorizationRequestEndpointURI());
        result.setDeviceAuthorizationEndpointURI(as.getDeviceAuthorizationEndpointURI());
        result.setScopes(as.getScopes());
        result.setResponseTypes(as.getResponseTypes());
        result.setResponseModes(as.getResponseModes());
        result.setGrantTypes(as.getGrantTypes());
        result.setTokenEndpointAuthMethods(as.getTokenEndpointAuthMethods());
        result.setTokenEndpointJWSAlgs(as.getTokenEndpointJWSAlgs());
        result.setIntrospectionEndpointAuthMethods(as.getIntrospectionEndpointAuthMethods());
        result.setIntrospectionEndpointJWSAlgs(as.getIntrospectionEndpointJWSAlgs());
        result.setRevocationEndpointAuthMethods(as.getRevocationEndpointAuthMethods());
        result.setRevocationEndpointJWSAlgs(as.getRevocationEndpointJWSAlgs());
        result.setRequestObjectJWSAlgs(as.getRequestObjectJWSAlgs());
        result.setRequestObjectJWEAlgs(as.getRequestObjectJWEAlgs());
        result.setRequestObjectJWEEncs(as.getRequestObjectJWEEncs());
        result.setSupportsRequestParam(as.supportsRequestParam());
        result.setSupportsRequestURIParam(as.supportsRequestURIParam());
        result.setRequiresRequestURIRegistration(as.requiresRequestURIRegistration());
        result.requiresPushedAuthorizationRequests(as.requiresPushedAuthorizationRequests());
        result.setSupportsAuthorizationResponseIssuerParam(as.supportsAuthorizationResponseIssuerParam());
        result.setCodeChallengeMethods(as.getCodeChallengeMethods());
        result.setBackChannelAuthenticationEndpointURI(as.getBackChannelAuthenticationEndpointURI());
        result.setBackChannelAuthenticationRequestJWSAlgs(as.getBackChannelAuthenticationRequestJWSAlgs());
        result.setSupportsBackChannelUserCodeParam(as.supportsBackChannelUserCodeParam());
        result.setBackChannelTokenDeliveryModes(as.getBackChannelTokenDeliveryModes());
        result.setPromptTypes(as.getPromptTypes());
        result.setOrganizationName(as.getOrganizationName());
        result.setJWKSet(as.getJWKSet());
        result.setSignedJWKSetURI(as.getSignedJWKSetURI());
        result.setClientRegistrationTypes(as.getClientRegistrationTypes());
        result.setClientRegistrationAuthnMethods(as.getClientRegistrationAuthnMethods());
        result.setClientRegistrationAuthnJWSAlgs(as.getClientRegistrationAuthnJWSAlgs());
        result.setFederationRegistrationEndpointURI(as.getFederationRegistrationEndpointURI());
        result.setUILocales(as.getUILocales());
        result.setServiceDocsURI(as.getServiceDocsURI());
        result.setPolicyURI(as.getPolicyURI());
        result.setTermsOfServiceURI(as.getTermsOfServiceURI());
        result.setSupportsTLSClientCertificateBoundAccessTokens(as.supportsTLSClientCertificateBoundAccessTokens());
        result.setDPoPJWSAlgs(as.getDPoPJWSAlgs());
        result.setAuthorizationJWSAlgs(as.getAuthorizationJWSAlgs());
        result.setAuthorizationJWEAlgs(as.getAuthorizationJWEAlgs());
        result.setAuthorizationJWEEncs(as.getAuthorizationJWEEncs());
        result.setAuthorizationDetailsTypes(as.getAuthorizationDetailsTypes());
        result.setIncrementalAuthorizationTypes(as.getIncrementalAuthorizationTypes());

        result.claimsInteractionUri = JSONObjectUtils.getURI(jsonObject, "claims_interaction_uri", null);
        result.umaProfilesSupported =
                JSONObjectUtils.getStringSet(jsonObject, "uma_profiles_supported", null);

        return result;
    }

    public static UmaAuthorizationServerMetadata parse(String s) throws ParseException {
        return parse(JSONObjectUtils.parse(s));
    }

    public URI getClaimsInteractionUri() {
        return claimsInteractionUri;
    }

    public void setClaimsInteractionUri(URI claimsInteractionUri) {
        this.claimsInteractionUri = claimsInteractionUri;
    }

    public Set<String> getUmaProfilesSupported() {
        return umaProfilesSupported;
    }

    public void setUmaProfilesSupported(Set<String> umaProfilesSupported) {
        this.umaProfilesSupported = umaProfilesSupported;
    }

}
