package ma.urbaneye.identity.city;

import ma.urbaneye.identity.city.dto.CityResponse;

public final class CityMapper {

    private CityMapper() {
    }

    public static CityResponse toResponse(City city) {

        return new CityResponse(
                city.getId(),
                city.getName(),
                city.getCode(),
                city.getRegion(),
                city.isEnabled(),
                city.getCreatedAt(),
                city.getUpdatedAt()
        );
    }
}