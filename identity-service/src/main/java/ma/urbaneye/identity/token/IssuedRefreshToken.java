package ma.urbaneye.identity.token;

import java.time.Instant;

public record IssuedRefreshToken(
        String token,
        Long userId,
        Instant expiresAt
) {

    @Override
    public String toString() {
        return "IssuedRefreshToken[token=REDACTED]";
    }
}