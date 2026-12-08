package ma.urbaneye.identity.security;

public interface JwtService {

    String generateAccessToken(
            CustomUserDetails userDetails
    );
}