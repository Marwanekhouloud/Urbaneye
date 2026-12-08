package ma.urbaneye.identity.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RsaJwtService implements JwtService {

    private final JwtEncoder jwtEncoder;

    @Value("${urbaneye.jwt.issuer}")
    private String issuer;

    @Value("${urbaneye.jwt.audience}")
    private String audience;

    @Value("${urbaneye.jwt.expiration}")
    private long expiration;

    public RsaJwtService(JwtEncoder jwtEncoder) {
        this.jwtEncoder = jwtEncoder;
    }

    @Override
    public String generateAccessToken(
            CustomUserDetails userDetails
    ) {

        Instant now = Instant.now();

        JwtClaimsSet.Builder claimsBuilder =
                JwtClaimsSet.builder()
                        .issuer(issuer)
                        .subject(userDetails.getId().toString())
                        .audience(List.of(audience))
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(expiration))
                        .id(UUID.randomUUID().toString())
                        .claim(
                                "roles",
                                List.of(userDetails.getRole().name())
                        );

        if (userDetails.getCityId() != null) {

            claimsBuilder.claim(
                    "city_id",
                    userDetails.getCityId()
            );
        }

        JwtClaimsSet claims = claimsBuilder.build();

        JwsHeader header = JwsHeader
                .with(SignatureAlgorithm.RS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}