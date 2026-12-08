package ma.urbaneye.identity.city.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCityRequest(

        @NotBlank(message = "City name is required")
        @Size(max = 100)
        String name,

        @NotBlank(message = "Region is required")
        @Size(max = 100)
        String region

) {
}