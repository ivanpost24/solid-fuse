package com.github.ivanpost24.solidfuse.client.oidc;

import com.nimbusds.openid.connect.sdk.rp.OIDCClientInformation;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientMetadata;

public record SolidOidcRegistrationResult(OIDCClientMetadata clientMetadata, OIDCClientInformation clientInformation) {
}
