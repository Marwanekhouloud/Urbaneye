package ma.urbaneye.identity.user;

import ma.urbaneye.identity.audit.AuditAction;
import ma.urbaneye.identity.audit.AuditService;
import ma.urbaneye.identity.audit.AuditTargetType;
import ma.urbaneye.identity.token.RefreshTokenService;
import ma.urbaneye.identity.city.City;
import ma.urbaneye.identity.city.CityService;

import ma.urbaneye.identity.role.Role;
import ma.urbaneye.identity.role.RoleName;
import ma.urbaneye.identity.role.RoleService;

import ma.urbaneye.identity.token.RefreshTokenRepository;

import ma.urbaneye.identity.security.PasswordPolicy;

import ma.urbaneye.identity.common.exception.BusinessRuleException;
import ma.urbaneye.identity.common.exception.ConflictException;
import ma.urbaneye.identity.common.exception.ResourceNotFoundException;

import ma.urbaneye.identity.user.dto.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.urbaneye.identity.security.CurrentUserService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Objects;

import java.util.Collection;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RoleService roleService;
    private final CityService cityService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final AuditService auditService;
    private final CurrentUserService currentUserService;

    public UserService(
            UserRepository userRepository,
            RoleService roleService,
            CityService cityService,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService,
            AuditService auditService,
            CurrentUserService currentUserService
    ) {

        this.userRepository = userRepository;
        this.roleService = roleService;
        this.cityService = cityService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.auditService = auditService;
        this.currentUserService = currentUserService;
    }

    // =========================
    // READ OPERATIONS
    // =========================

    public User getById(Long id) {

        return userRepository.findByIdWithDetails(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );
    }

    public UserResponse findById(Long id) {

        return UserMapper.toResponse(
                getById(id)
        );
    }

    public Page<UserResponse> findAll(
            Pageable pageable) {

        return userRepository.findAll(pageable)
                .map(UserMapper::toResponse);
    }

    public Page<UserResponse> findAllByCity(
            Long cityId,
            Pageable pageable) {

        cityService.getById(cityId);

        return userRepository
                .findAllByCity_Id(cityId, pageable)
                .map(UserMapper::toResponse);
    }

    public Page<UserResponse> findAllByRole(
            RoleName roleName,
            Pageable pageable) {

        return userRepository
                .findAllByRole_Name(roleName, pageable)
                .map(UserMapper::toResponse);
    }

    public Page<UserResponse> findAllByCityAndRole(
            Long cityId,
            RoleName roleName,
            Pageable pageable) {

        cityService.getById(cityId);

        return userRepository
                .findAllByCity_IdAndRole_Name(
                        cityId,
                        roleName,
                        pageable
                )
                .map(UserMapper::toResponse);
    }

    // =========================
    // CREATE USER
    // =========================

    @Transactional
    public UserResponse registerCitizen(
            CreateUserRequest request
    ) {

        if (request.role() != RoleName.CITIZEN) {
            throw new AccessDeniedException(
                    "Public registration is restricted to citizens"
            );
        }

        return createInternal(request, null);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public UserResponse create(
            CreateUserRequest request,
            Long actorId
    ) {

        actorId = currentUserService.getUserId();

        User actor = getById(actorId);

        if (!actor.isEnabled()) {
            throw new AccessDeniedException("Account disabled");
        }

        RoleName actorRole = actor.getRole().getName();

        if (actorRole == RoleName.SUPER_ADMIN
                && currentUserService.isSuperAdmin()) {

            return createInternal(request, actorId);
        }

        if (actorRole != RoleName.CITY_ADMIN
                || !currentUserService.isCityAdmin()) {

            throw new AccessDeniedException("Access denied");
        }

        if (request.role() != RoleName.AGENT) {

            throw new AccessDeniedException(
                    "City administrators can only create agents"
            );
        }

        if (actor.getCity() == null
                || !actor.getCity().isEnabled()
                || !Objects.equals(
                actor.getCity().getId(),
                request.cityId()
        )) {

            throw new AccessDeniedException(
                    "Access to another city is forbidden"
            );
        }

        return createInternal(request, actorId);
    }

    private UserResponse createInternal(
            CreateUserRequest request,
            Long actorId
    ) {

        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)) {

            throw new ConflictException(
                    "Email already exists"
            );
        }

        PasswordPolicy.validate(request.password());

        Role role = roleService.getByName(request.role());

        City city = resolveCity(
                request.role(),
                request.cityId()
        );

        String passwordHash =
                passwordEncoder.encode(request.password());

        User user = new User(
                request.firstName().strip(),
                request.lastName().strip(),
                email,
                passwordHash,
                normalizePhone(request.phoneNumber()),
                role,
                city
        );

        User savedUser = userRepository.saveAndFlush(user);

        auditService.log(
                actorId,
                AuditAction.USER_CREATED,
                AuditTargetType.USER,
                savedUser.getId(),
                "User account created"
        );

        return UserMapper.toResponse(savedUser);
    }

    // =========================
    // PROFILE MANAGEMENT
    // =========================

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public UserResponse updateProfile(
            Long userId,
            UpdateProfileRequest request,
            Long actorId
    ) {

        actorId = currentUserService.getUserId();

        User user = getByIdForUpdate(userId);

        if (Objects.equals(userId, actorId)) {

            if (!user.isEnabled()) {
                throw new AccessDeniedException("Account disabled");
            }

        } else {

            checkManagementPermission(user);
        }

        user.updateProfile(
                request.firstName().strip(),
                request.lastName().strip(),
                normalizePhone(request.phoneNumber())
        );

        userRepository.flush();

        auditService.log(
                actorId,
                AuditAction.PROFILE_UPDATED,
                AuditTargetType.USER,
                userId,
                "User profile updated"
        );

        return UserMapper.toResponse(user);
    }

    // =========================
    // PASSWORD MANAGEMENT
    // =========================

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public void changePassword(
            Long userId,
            ChangePasswordRequest request
    ) {

        if (!Objects.equals(
                userId,
                currentUserService.getUserId()
        )) {

            throw new AccessDeniedException("Access denied");
        }

        User user = getByIdForUpdate(userId);

        if (!user.isEnabled()) {

            throw new BusinessRuleException(
                    "User account is disabled"
            );
        }

        PasswordPolicy.validate(request.newPassword());

        if (request.currentPassword() == null
                || request.currentPassword().getBytes(
                java.nio.charset.StandardCharsets.UTF_8
        ).length > 72
                || !passwordEncoder.matches(
                request.currentPassword(),
                user.getPasswordHash()
        )) {

            throw new BusinessRuleException(
                    "Current password is incorrect"
            );
        }

        if (passwordEncoder.matches(
                request.newPassword(),
                user.getPasswordHash()
        )) {

            throw new BusinessRuleException(
                    "New password must be different"
            );
        }

        String newPasswordHash =
                passwordEncoder.encode(request.newPassword());

        user.changePasswordHash(newPasswordHash);

        userRepository.flush();

        revokeSessions(userId);

        auditService.log(
                userId,
                AuditAction.PASSWORD_CHANGED,
                AuditTargetType.USER,
                userId,
                "Password changed"
        );
    }

    // =========================
    // ROLE AND CITY ASSIGNMENT
    // =========================

    @Transactional
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public UserResponse changeAssignment(
            Long userId,
            ChangeAssignmentRequest request,
            Long actorId
    ) {

        actorId = currentUserService.getUserId();

        User actor = getById(actorId);

        if (!actor.isEnabled()
                || actor.getRole().getName()
                != RoleName.SUPER_ADMIN) {

            throw new AccessDeniedException("Access denied");
        }

        if (Objects.equals(userId, actorId)) {

            throw new BusinessRuleException(
                    "Cannot change your own assignment"
            );
        }

        User user = getByIdForUpdate(userId);

        Role role = roleService.getByName(request.role());

        City city = resolveCity(
                request.role(),
                request.cityId()
        );

        RoleName previousRole =
                user.getRole().getName();

        Long previousCityId =
                user.getCity() == null
                        ? null
                        : user.getCity().getId();

        if (previousRole == request.role()
                && Objects.equals(
                previousCityId,
                request.cityId()
        )) {

            return UserMapper.toResponse(user);
        }

        user.changeAssignment(role, city);

        userRepository.flush();

        UserResponse response =
                UserMapper.toResponse(user);

        revokeSessions(userId);

        auditService.log(
                actorId,
                AuditAction.ROLE_CHANGED,
                AuditTargetType.USER,
                userId,
                "Assignment changed: "
                        + previousRole
                        + " -> "
                        + role.getName()
                        + "; city: "
                        + previousCityId
                        + " -> "
                        + request.cityId()
        );

        return response;
    }

    // =========================
    // ACCOUNT STATUS
    // =========================

    @Transactional
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public UserResponse enable(
            Long userId,
            Long actorId
    ) {

        actorId = currentUserService.getUserId();

        User user = getByIdForUpdate(userId);

        checkManagementPermission(user);

        if (user.isEnabled()) {
            return UserMapper.toResponse(user);
        }

        RoleName roleName = user.getRole().getName();

        if (roleName == RoleName.AGENT
                || roleName == RoleName.CITY_ADMIN) {

            if (user.getCity() == null
                    || !user.getCity().isEnabled()) {

                throw new BusinessRuleException(
                        "The assigned city is disabled or missing"
                );
            }
        }

        user.enable();

        userRepository.flush();

        auditService.log(
                actorId,
                AuditAction.USER_ENABLED,
                AuditTargetType.USER,
                userId,
                "User account enabled"
        );

        return UserMapper.toResponse(user);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public UserResponse disable(
            Long userId,
            Long actorId
    ) {

        actorId = currentUserService.getUserId();

        if (Objects.equals(userId, actorId)) {

            throw new BusinessRuleException(
                    "Cannot disable your own account"
            );
        }

        User user = getByIdForUpdate(userId);

        checkManagementPermission(user);

        if (!user.isEnabled()) {
            return UserMapper.toResponse(user);
        }

        user.disable();

        userRepository.flush();

        UserResponse response =
                UserMapper.toResponse(user);

        revokeSessions(userId);

        auditService.log(
                actorId,
                AuditAction.USER_DISABLED,
                AuditTargetType.USER,
                userId,
                "User account disabled"
        );

        return response;
    }



    // =========================
    // PRIVATE HELPERS
    // =========================

    private City resolveCity(
            RoleName roleName,
            Long cityId) {

        if (roleName == RoleName.SUPER_ADMIN) {

            if (cityId != null) {

                throw new BusinessRuleException(
                        "Super admin cannot belong to a city"
                );
            }

            return null;
        }

        if (cityId == null) {

            if (roleName == RoleName.AGENT
                    || roleName == RoleName.CITY_ADMIN) {

                throw new BusinessRuleException(
                        "A city is required for this role"
                );
            }

            return null;
        }

        return cityService.getEnabledById(cityId);
    }

    private void revokeSessions(Long userId) {

        refreshTokenService.revokeAll(userId);
    }

    private String normalizeEmail(String email) {

        return email.strip()
                .toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phoneNumber) {

        if (phoneNumber == null
                || phoneNumber.isBlank()) {

            return null;
        }

        return phoneNumber.strip();
    }

    private User getByIdForUpdate(Long id) {

        return userRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        )
                );
    }
    private void checkManagementPermission(User target) {

        User actor = getById(
                currentUserService.getUserId()
        );

        if (!actor.isEnabled()) {
            throw new AccessDeniedException("Account disabled");
        }

        RoleName actorRole = actor.getRole().getName();

        if (actorRole == RoleName.SUPER_ADMIN
                && currentUserService.isSuperAdmin()) {

            return;
        }

        if (actorRole != RoleName.CITY_ADMIN
                || !currentUserService.isCityAdmin()) {

            throw new AccessDeniedException("Access denied");
        }

        RoleName targetRole = target.getRole().getName();

        if (targetRole != RoleName.AGENT
                && targetRole != RoleName.CITIZEN) {

            throw new AccessDeniedException(
                    "You cannot manage this user"
            );
        }

        if (actor.getCity() == null
                || !actor.getCity().isEnabled()
                || target.getCity() == null
                || !Objects.equals(
                actor.getCity().getId(),
                target.getCity().getId()
        )) {

            throw new AccessDeniedException(
                    "Access to another city is forbidden"
            );
        }
    }

    @PreAuthorize("isAuthenticated()")
    public UserResponse findCurrentUser() {

        User user = getById(
                currentUserService.getUserId()
        );

        if (!user.isEnabled()) {
            throw new AccessDeniedException("Account disabled");
        }

        return UserMapper.toResponse(user);
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public UserResponse findManagedUser(Long userId) {

        User user = getById(userId);

        checkManagementPermission(user);

        return UserMapper.toResponse(user);
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public Page<UserResponse> findManagedUsers(
            Long cityId,
            RoleName roleName,
            Pageable pageable
    ) {

        User actor = getById(
                currentUserService.getUserId()
        );

        if (!actor.isEnabled()) {
            throw new AccessDeniedException("Account disabled");
        }

        RoleName actorRole = actor.getRole().getName();

        // SUPER ADMIN
        if (actorRole == RoleName.SUPER_ADMIN
                && currentUserService.isSuperAdmin()) {

            if (cityId != null && roleName != null) {
                return findAllByCityAndRole(
                        cityId,
                        roleName,
                        pageable
                );
            }

            if (cityId != null) {
                return findAllByCity(cityId, pageable);
            }

            if (roleName != null) {
                return findAllByRole(roleName, pageable);
            }

            return findAll(pageable);
        }

        // CITY ADMIN
        if (actorRole != RoleName.CITY_ADMIN
                || !currentUserService.isCityAdmin()
                || actor.getCity() == null
                || !actor.getCity().isEnabled()) {

            throw new AccessDeniedException("Access denied");
        }

        Long actorCityId = actor.getCity().getId();

        if (cityId != null
                && !Objects.equals(cityId, actorCityId)) {

            throw new AccessDeniedException(
                    "Access to another city is forbidden"
            );
        }

        if (roleName != null) {

            if (roleName != RoleName.AGENT
                    && roleName != RoleName.CITIZEN) {

                throw new AccessDeniedException(
                        "Access to this role is forbidden"
                );
            }

            return findAllByCityAndRole(
                    actorCityId,
                    roleName,
                    pageable
            );
        }

        return userRepository
                .findAllByCity_IdAndRole_NameIn(
                        actorCityId,
                        List.of(
                                RoleName.AGENT,
                                RoleName.CITIZEN
                        ),
                        pageable
                )
                .map(UserMapper::toResponse);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public UserResponse updateManagedProfile(
            Long userId,
            UpdateProfileRequest request
    ) {

        User user = getByIdForUpdate(userId);

        checkManagementPermission(user);

        return updateProfile(
                userId,
                request,
                currentUserService.getUserId()
        );
    }
}