package ma.urbaneye.identity.role;

import ma.urbaneye.identity.role.dto.RoleResponse;

public final class RoleMapper {

    private RoleMapper() {
    }

    public static RoleResponse toResponse(Role role) {

        return new RoleResponse(
                role.getId(),
                role.getName(),
                role.getDescription()
        );
    }
}