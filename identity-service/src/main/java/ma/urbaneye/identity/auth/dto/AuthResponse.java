package ma.urbaneye.identity.auth.dto;

import ma.urbaneye.identity.user.dto.UserResponse;

public record AuthResponse(

        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserResponse user

) {
}