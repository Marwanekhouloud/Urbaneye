package ma.urbaneye.identity.auth.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(

        @NotBlank
        @Size(max = 100)
        String firstName,

        @NotBlank
        @Size(max = 100)
        String lastName,

        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @Size(max = 30)
        String phoneNumber,

        @Positive
        Long cityId

) {
}