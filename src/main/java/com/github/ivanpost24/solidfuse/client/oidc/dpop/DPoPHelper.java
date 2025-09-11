package com.github.ivanpost24.solidfuse.client.oidc.dpop;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.bc.BouncyCastleProviderSingleton;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.gen.JWKGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.oauth2.sdk.dpop.DPoPProofFactory;
import com.nimbusds.oauth2.sdk.dpop.DefaultDPoPProofFactory;
import com.nimbusds.openid.connect.sdk.op.OIDCProviderMetadata;

import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class DPoPHelper {

    private static final List<JWSAlgorithm> algorithmPreferenceOrder = List.of(
            JWSAlgorithm.RS256,
            JWSAlgorithm.RS384,
            JWSAlgorithm.RS512,
            JWSAlgorithm.PS256,
            JWSAlgorithm.PS384,
            JWSAlgorithm.PS512,
            JWSAlgorithm.EdDSA,
            JWSAlgorithm.Ed25519,
            JWSAlgorithm.ES256,
            JWSAlgorithm.ES384,
            JWSAlgorithm.ES512,
            JWSAlgorithm.ES256K
    );

    public static DPoPProofFactory createDPoPProofFactory(OIDCProviderMetadata oidcProviderMetadata) throws NoSuchAlgorithmException, JOSEException {
        Set<JWSAlgorithm> algorithms = new HashSet<>(oidcProviderMetadata.getDPoPJWSAlgs());
        JWSAlgorithm algorithm = algorithmPreferenceOrder.stream()
                .filter(algorithms::contains)
                .findFirst()
                .orElseThrow(() ->
                        new NoSuchAlgorithmException(
                                "No key signing algorithm supported by both the OpenID provider and the client"));
        return new DefaultDPoPProofFactory(generateKey(algorithm), algorithm);
    }

    public static JWK generateKey(JWSAlgorithm jwsAlgorithm) throws NoSuchAlgorithmException, JOSEException {
        JWKGenerator<?> generator;
        if (jwsAlgorithm.equals(JWSAlgorithm.RS256)
                || jwsAlgorithm.equals(JWSAlgorithm.RS384)
                || jwsAlgorithm.equals(JWSAlgorithm.RS512)
                || jwsAlgorithm.equals(JWSAlgorithm.PS256)
                || jwsAlgorithm.equals(JWSAlgorithm.PS384)
                || jwsAlgorithm.equals(JWSAlgorithm.PS512)) {
            generator = new RSAKeyGenerator(2048);
        } else if (jwsAlgorithm.equals(JWSAlgorithm.ES256)
                || jwsAlgorithm.equals(JWSAlgorithm.ES384)
                || jwsAlgorithm.equals(JWSAlgorithm.ES512)) {
            generator = new ECKeyGenerator(Curve.P_256);
        } else if (jwsAlgorithm.equals(JWSAlgorithm.Ed25519)
                || jwsAlgorithm.equals(JWSAlgorithm.EdDSA)) {
            generator = new ECKeyGenerator(Curve.Ed25519);
        } else if (jwsAlgorithm.equals(JWSAlgorithm.ES256K)) {
            generator = new ECKeyGenerator(Curve.SECP256K1)
                    .provider(BouncyCastleProviderSingleton.getInstance());
        } else {
            throw new NoSuchAlgorithmException("No known key generation algorithm for " + jwsAlgorithm);
        }
        return generator
                .keyUse(KeyUse.SIGNATURE)
                .keyID(UUID.randomUUID().toString())
                .algorithm(jwsAlgorithm)  // Theoretically optional, but required by most implementations
                .generate();
    }

    private DPoPHelper() {
        throw new UnsupportedOperationException();
    }

}
