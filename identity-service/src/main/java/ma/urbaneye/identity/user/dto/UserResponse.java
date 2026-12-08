package ma.urbaneye.identity.user.dto;

import ma.urbaneye.identity.city.dto.CityResponse;
import ma.urbaneye.identity.role.RoleName;

import java.time.Instant;

public record UserResponse(

        Long id,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        boolean enabled,
        RoleName role,
        CityResponse city,
        Instant createdAt,
        Instant updatedAt

) {
}