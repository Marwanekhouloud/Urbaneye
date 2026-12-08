package ma.urbaneye.identity.role.dto;

import ma.urbaneye.identity.role.RoleName;

public record RoleResponse(
        Long id,
        RoleName name,
        String description
) {
}