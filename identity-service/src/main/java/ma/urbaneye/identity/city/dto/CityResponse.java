package ma.urbaneye.identity.city.dto;

import java.time.Instant;

public record CityResponse(

        Long id,
        String name,
        String code,
        String region,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt

) {
}