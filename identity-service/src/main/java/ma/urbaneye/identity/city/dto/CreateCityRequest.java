package ma.urbaneye.identity.city.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCityRequest(

        @NotBlank(message = "City name is required")
        @Size(max = 100)
        String name,

        @NotBlank(message = "City code is required")
        @Size(max = 50)
        String code,

        @NotBlank(message = "Region is required")
        @Size(max = 100)
        String region

) {
}