package ma.urbaneye.identity.token;

import ma.urbaneye.identity.audit.AuditAction;
import ma.urbaneye.identity.audit.AuditService;
import ma.urbaneye.identity.audit.AuditTargetType;

import ma.urbaneye.identity.common.exception.InvalidRefreshTokenException;

import ma.urbaneye.identity.role.RoleName;
import ma.urbaneye.identity.user.User;
import ma.urbaneye.identity.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import java.time.Duration;
import java.time.Instant;

import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32;

    private final SecureRandom secureRandom =
            new SecureRandom();

    private final RefreshTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    private final Duration tokenTtl;

    public RefreshTokenService(
            RefreshTokenRepository tokenRepository,
            UserRepository userRepository,
            AuditService auditService,
            @Value("${urbaneye.security.refresh-token.ttl:7d}")
            Duration tokenTtl) {

        if (tokenTtl.isZero() || tokenTtl.isNegative()) {
            throw new IllegalArgumentException(
                    "Refresh token TTL must be positive"
            );
        }

        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.tokenTtl = tokenTtl;
    }

    // =========================
    // GENERATE
    // =========================

    @Transactional
    public IssuedRefreshToken generate(Long userId) {

        User user = lockUser(userId);

        validateUser(user);

        return issueToken(user);
    }

    // =========================
    // ROTATE
    // =========================

    @Transactional
    public IssuedRefreshToken rotate(String rawToken) {

        validateRawToken(rawToken);

        String tokenHash = hashToken(rawToken);

        Long userId = tokenRepository
                .findUserIdByTokenHash(tokenHash)
                .orElseThrow(
                        InvalidRefreshTokenException::new
                );

        User user = lockUser(userId);

        RefreshToken oldToken = tokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(
                        InvalidRefreshTokenException::new
                );

        if (oldToken.isRevoked()) {

            auditService.logIndependent(
                    null,
                    AuditAction.TOKEN_REUSE_DETECTED,
                    AuditTargetType.SESSION,
                    oldToken.getId(),
                    "Revoked refresh token presented"
            );

            throw new InvalidRefreshTokenException();
        }

        if (oldToken.isExpired()) {
            throw new InvalidRefreshTokenException();
        }

        validateUser(user);

        oldToken.revoke();

        IssuedRefreshToken newToken = issueToken(user);

        tokenRepository.flush();

        auditService.log(
                userId,
                AuditAction.TOKEN_REFRESHED,
                AuditTargetType.SESSION,
                oldToken.getId(),
                "Refresh token rotated"
        );

        return newToken;
    }

    // =========================
    // REVOKE ONE SESSION
    // =========================

    @Transactional
    public void revoke(String rawToken) {

        validateRawToken(rawToken);

        String tokenHash = hashToken(rawToken);

        tokenRepository.findUserIdByTokenHash(tokenHash)
                .ifPresent(userId -> {

                    lockUser(userId);

                    tokenRepository
                            .findByTokenHashForUpdate(tokenHash)
                            .ifPresent(token -> {

                                if (!token.isRevoked()) {

                                    token.revoke();

                                    auditService.log(
                                            userId,
                                            AuditAction.TOKEN_REVOKED,
                                            AuditTargetType.SESSION,
                                            token.getId(),
                                            "Refresh token revoked"
                                    );
                                }
                            });
                });
    }

    // =========================
    // REVOKE ALL SESSIONS
    // =========================

    @Transactional
    public int revokeAll(Long userId) {

        lockUser(userId);

        return tokenRepository.revokeAllByUserId(
                userId,
                Instant.now()
        );
    }

    // =========================
    // PRIVATE HELPERS
    // =========================

    private IssuedRefreshToken issueToken(User user) {

        String rawToken = generateRawToken();

        String tokenHash = hashToken(rawToken);

        Instant expiresAt =
                Instant.now().plus(tokenTtl);

        RefreshToken refreshToken = new RefreshToken(
                tokenHash,
                user,
                expiresAt
        );

        tokenRepository.save(refreshToken);

        return new IssuedRefreshToken(
                rawToken,
                user.getId(),
                expiresAt
        );
    }

    private String generateRawToken() {

        byte[] bytes = new byte[TOKEN_BYTES];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private String hashToken(String rawToken) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(
                        InvalidRefreshTokenException::new
                );
    }

    private void validateUser(User user) {

        if (!user.isEnabled()) {
            throw new InvalidRefreshTokenException();
        }

        RoleName role = user.getRole().getName();

        if (role == RoleName.AGENT
                || role == RoleName.CITY_ADMIN) {

            if (user.getCity() == null
                    || !user.getCity().isEnabled()) {

                throw new InvalidRefreshTokenException();
            }
        }
    }

    private void validateRawToken(String rawToken) {

        if (rawToken == null
                || !rawToken.matches("[A-Za-z0-9_-]{43}")) {

            throw new InvalidRefreshTokenException();
        }
    }
}