package ma.urbaneye.identity.security;

import ma.urbaneye.identity.common.exception.BusinessRuleException;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    public static void validate(String password) {

        if (password == null || password.isBlank()) {

            throw new BusinessRuleException(
                    "Password is required"
            );
        }

        if (password.length() < 8) {

            throw new BusinessRuleException(
                    "Password must contain at least 8 characters"
            );
        }

        if (password.getBytes(StandardCharsets.UTF_8)
                .length > 72) {

            throw new BusinessRuleException(
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }
    }
}