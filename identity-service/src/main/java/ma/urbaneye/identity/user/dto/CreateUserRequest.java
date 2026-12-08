package ma.urbaneye.identity.user.dto;

import jakarta.validation.constraints.*;
import ma.urbaneye.identity.role.RoleName;

public record CreateUserRequest(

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

        @NotNull
        RoleName role,

        @Positive
        Long cityId

) {
}