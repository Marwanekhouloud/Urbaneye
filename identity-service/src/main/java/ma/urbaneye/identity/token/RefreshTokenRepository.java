package ma.urbaneye.identity.token;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(
            String tokenHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM RefreshToken t
        WHERE t.tokenHash = :tokenHash
        """)
    Optional<RefreshToken> findByTokenHashForUpdate(
            @Param("tokenHash") String tokenHash
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        UPDATE RefreshToken t
        SET t.revokedAt = :revokedAt
        WHERE t.user.id = :userId
        AND t.revokedAt IS NULL
        """)
    int revokeAllByUserId(
            @Param("userId") Long userId,
            @Param("revokedAt") Instant revokedAt
    );

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
        DELETE FROM RefreshToken t
        WHERE t.expiresAt < :before
        """)
    int deleteExpiredTokens(
            @Param("before") Instant before
    );


    @Query("""
    SELECT t.user.id
    FROM RefreshToken t
    WHERE t.tokenHash = :tokenHash
    """)
    Optional<Long> findUserIdByTokenHash(
            @Param("tokenHash") String tokenHash
    );
}