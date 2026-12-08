package ma.urbaneye.identity.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import org.springframework.security.converter.RsaKeyConverters;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import java.io.IOException;
import java.io.InputStream;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import java.util.List;

@Configuration
public class JwtConfig {

    @Value("${urbaneye.jwt.private-key}")
    private Resource privateKeyResource;

    @Value("${urbaneye.jwt.public-key}")
    private Resource publicKeyResource;

    @Value("${urbaneye.jwt.issuer}")
    private String issuer;

    @Value("${urbaneye.jwt.audience}")
    private String audience;

    @Bean
    public RSAPrivateKey rsaPrivateKey() throws IOException {

        try (InputStream input = privateKeyResource.getInputStream()) {

            return RsaKeyConverters.pkcs8().convert(input);
        }
    }

    @Bean
    public RSAPublicKey rsaPublicKey() throws IOException {

        try (InputStream input = publicKeyResource.getInputStream()) {

            return RsaKeyConverters.x509().convert(input);
        }
    }

    @Bean
    public JwtEncoder jwtEncoder(
            RSAPublicKey publicKey,
            RSAPrivateKey privateKey
    ) {

        return NimbusJwtEncoder
                .withKeyPair(publicKey, privateKey)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAPublicKey publicKey) {

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(issuer);

        OAuth2TokenValidator<Jwt> audienceValidator =
                new JwtClaimValidator<List<String>>(
                        "aud",
                        aud -> aud != null && aud.contains(audience)
                );

        OAuth2TokenValidator<Jwt> expirationValidator =
                new JwtClaimValidator<>(
                        "exp",
                        expiration -> expiration != null
                );

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        issuerValidator,
                        audienceValidator,
                        expirationValidator
                )
        );

        return decoder;
    }
}