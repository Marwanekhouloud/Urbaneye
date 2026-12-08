package ma.urbaneye.identity.user;

import ma.urbaneye.identity.city.CityMapper;
import ma.urbaneye.identity.user.dto.UserResponse;

public final class UserMapper {

    private UserMapper() {
    }

    public static UserResponse toResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.isEnabled(),
                user.getRole().getName(),

                user.getCity() == null
                        ? null
                        : CityMapper.toResponse(
                        user.getCity()
                ),

                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}