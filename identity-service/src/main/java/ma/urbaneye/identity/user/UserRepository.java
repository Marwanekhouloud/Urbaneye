package ma.urbaneye.identity.user;



import ma.urbaneye.identity.role.RoleName;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository
        extends JpaRepository<User, Long> {

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
        SELECT u FROM User u
        JOIN FETCH u.role
        LEFT JOIN FETCH u.city
        WHERE LOWER(u.email) = LOWER(:email)
        """)
    Optional<User> findByEmailWithDetails(
            @Param("email") String email
    );

    @Query("""
        SELECT u FROM User u
        JOIN FETCH u.role
        LEFT JOIN FETCH u.city
        WHERE u.id = :id
        """)
    Optional<User> findByIdWithDetails(
            @Param("id") Long id
    );

    @Override
    @EntityGraph(attributePaths = {"role", "city"})
    Page<User> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"role", "city"})
    Page<User> findAllByCity_Id(
            Long cityId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"role", "city"})
    Page<User> findAllByRole_Name(
            RoleName roleName,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"role", "city"})
    Page<User> findAllByCity_IdAndRole_Name(
            Long cityId,
            RoleName roleName,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT u FROM User u
    WHERE u.id = :id
    """)
    Optional<User> findByIdForUpdate(
            @Param("id") Long id
    );

    Page<User> findAllByCity_IdAndRole_NameIn(
            Long cityId,
            Collection<RoleName> roles,
            Pageable pageable
    );

    long countByCity_IdAndEnabledTrue(Long cityId);
}