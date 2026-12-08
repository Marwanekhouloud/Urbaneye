package ma.urbaneye.identity.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import ma.urbaneye.identity.role.RoleName;

public record ChangeAssignmentRequest(

        @NotNull
        RoleName role,

        @Positive
        Long cityId

) {
}