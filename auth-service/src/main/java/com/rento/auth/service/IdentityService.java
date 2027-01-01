package com.rento.auth.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.auth.api.ApiError;
import com.rento.auth.api.ApiException;
import com.rento.auth.api.AuthDtos;
import com.rento.auth.api.PageResponse;
import com.rento.auth.domain.AuditLog;
import com.rento.auth.domain.OutboxEvent;
import com.rento.auth.domain.OwnerVerificationStatus;
import com.rento.auth.domain.PasswordResetToken;
import com.rento.auth.domain.RefreshToken;
import com.rento.auth.domain.Role;
import com.rento.auth.domain.RoleCode;
import com.rento.auth.domain.User;
import com.rento.auth.domain.UserAddress;
import com.rento.auth.domain.UserProfile;
import com.rento.auth.domain.UserStatus;
import com.rento.auth.domain.VerificationRequest;
import com.rento.auth.domain.VerificationRequestStatus;
import com.rento.auth.repo.AuditLogRepository;
import com.rento.auth.repo.OutboxEventRepository;
import com.rento.auth.repo.PasswordResetTokenRepository;
import com.rento.auth.repo.RefreshTokenRepository;
import com.rento.auth.repo.RoleRepository;
import com.rento.auth.repo.UserAddressRepository;
import com.rento.auth.repo.UserProfileRepository;
import com.rento.auth.repo.UserRepository;
import com.rento.auth.repo.VerificationRequestRepository;
import com.rento.auth.security.LoginRateLimiter;
import com.rento.auth.security.Rs256JwtService;
import com.rento.auth.security.TokenCrypto;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository profileRepository;
    private final UserAddressRepository addressRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final VerificationRequestRepository verificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final Rs256JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;
    private final long refreshExpirationDays;
    private final long resetTokenMinutes;

    public IdentityService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserProfileRepository profileRepository,
            UserAddressRepository addressRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository resetTokenRepository,
            VerificationRequestRepository verificationRepository,
            AuditLogRepository auditLogRepository,
            OutboxEventRepository outboxEventRepository,
            PasswordEncoder passwordEncoder,
            Rs256JwtService jwtService,
            LoginRateLimiter rateLimiter,
            ObjectMapper objectMapper,
            @Value("${rento.auth.refresh-expiration-days:7}") long refreshExpirationDays,
            @Value("${rento.auth.reset-token-minutes:20}") long resetTokenMinutes) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.profileRepository = profileRepository;
        this.addressRepository = addressRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.verificationRepository = verificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
        this.refreshExpirationDays = refreshExpirationDays;
        this.resetTokenMinutes = resetTokenMinutes;
    }

    @Transactional
    public AuthDtos.UserSummary register(AuthDtos.RegisterRequest request) {
        validatePasswordLength(request.password());
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "An account with this email already exists",
                    List.of(new ApiError.FieldViolation("email", "Email is already registered")));
        }

        Role userRole = roleRepository.findByCode(RoleCode.USER.name())
                .orElseThrow(() -> new IllegalStateException("USER role missing from roles table"));
        User user = userRepository.save(new User(email, passwordEncoder.encode(request.password()), Set.of(userRole)));
        UserProfile profile = profileRepository.save(new UserProfile(user.getId(), request.displayName().trim()));
        return toUserSummary(user, profile);
    }

    @Transactional
    public AuthSession login(AuthDtos.LoginRequest request, String clientIp) {
        String email = normalizeEmail(request.email());
        String rateKey = clientIp + ":" + email;
        if (!rateLimiter.tryConsume(rateKey)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Too many login attempts. Please try again later.");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "Invalid email or password"));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_SUSPENDED", "Your account has been suspended");
        }

        rateLimiter.reset(rateKey);
        UserProfile profile = getOrRequireProfile(user.getId());
        String rawRefresh = issueRefreshToken(user.getId(), UUID.randomUUID().toString());
        String accessToken = jwtService.issueAccessToken(user);
        return new AuthSession(accessToken, jwtService.getAccessExpirationSeconds(), rawRefresh,
                toUserSummary(user, profile));
    }

    // Commit family revocation and expiry even when throwing ApiException on token reuse/expiry
    @Transactional(noRollbackFor = ApiException.class)
    public AuthSession refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH", "Refresh token is required");
        }
        String hash = TokenCrypto.sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH",
                        "Invalid refresh token"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Reuse detection: revoke entire token family
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_REUSED",
                    "Refresh token reuse detected; session revoked");
        }
        if (existing.getExpiresAt().isBefore(now)) {
            existing.revoke(now, null);
            refreshTokenRepository.save(existing);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_EXPIRED", "Refresh token expired");
        }

        User user = userRepository.findById(existing.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> {
                    refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
                    return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Account unavailable");
                });

        String nextRaw = TokenCrypto.generateOpaqueToken();
        RefreshToken nextToken = refreshTokenRepository.save(new RefreshToken(
                user.getId(),
                existing.getFamilyId(),
                TokenCrypto.sha256Hex(nextRaw),
                now.plus(refreshExpirationDays, ChronoUnit.DAYS)));
        existing.revoke(now, nextToken.getId());
        refreshTokenRepository.save(existing);

        UserProfile profile = getOrRequireProfile(user.getId());
        return new AuthSession(jwtService.issueAccessToken(user), jwtService.getAccessExpirationSeconds(),
                nextRaw, toUserSummary(user, profile));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = TokenCrypto.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash)
                .ifPresent(token -> refreshTokenRepository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserSummary getUserSummary(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                        "Authentication is required"));
        return toUserSummary(user, getOrRequireProfile(user.getId()));
    }

    @Transactional
    public String forgotPassword(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        return userRepository.findByEmailIgnoreCase(email)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .map(user -> {
                    String rawToken = TokenCrypto.generateOpaqueToken();
                    resetTokenRepository.save(new PasswordResetToken(
                            user.getId(),
                            TokenCrypto.sha256Hex(rawToken),
                            Instant.now().plus(resetTokenMinutes, ChronoUnit.MINUTES)));
                    return rawToken;
                })
                .orElse(null);
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        validatePasswordLength(request.newPassword());
        String hash = TokenCrypto.sha256Hex(request.token());
        PasswordResetToken reset = resetTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN",
                        "Invalid or expired reset token"));
        Instant now = Instant.now();
        if (reset.getUsedAt() != null || reset.getExpiresAt().isBefore(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Invalid or expired reset token");
        }
        User user = userRepository.findById(reset.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN",
                        "Invalid or expired reset token"));
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        reset.markUsed(now);
        resetTokenRepository.save(reset);
        refreshTokenRepository.revokeAllForUser(user.getId(), now);
    }

    @Transactional(readOnly = true)
    public AuthDtos.ProfileResponse getProfile(String userId) {
        User user = findUser(userId);
        UserProfile profile = getOrRequireProfile(userId);
        List<AuthDtos.AddressResponse> addresses = addressRepository.findByUserId(userId).stream()
                .map(this::toAddressResponse)
                .toList();
        return new AuthDtos.ProfileResponse(
                user.getId(), user.getEmail(), profile.getDisplayName(), profile.getPhone(),
                roleNames(user), user.getStatus(), profile.getOwnerVerification(), profile.getVersion(), addresses);
    }

    @Transactional
    public AuthDtos.ProfileResponse updateProfile(String userId, AuthDtos.UpdateProfileRequest request) {
        UserProfile profile = getOrRequireProfile(userId);
        if (!profile.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "Profile was modified concurrently; please reload and retry");
        }
        profile.setDisplayName(request.displayName().trim());
        profile.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        profileRepository.save(profile);
        return getProfile(userId);
    }

    @Transactional
    public AuthDtos.AddressResponse addAddress(String userId, AuthDtos.AddressRequest request) {
        UserAddress saved = addressRepository.save(new UserAddress(
                userId, request.line1().trim(), request.city().trim(),
                request.locality().trim(), request.postalCode().trim(), request.state().trim()));
        return toAddressResponse(saved);
    }

    @Transactional
    public void deleteAddress(String userId, String addressId) {
        UserAddress address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ADDRESS_NOT_FOUND", "Address not found"));
        addressRepository.delete(address);
    }

    @Transactional
    public AuthDtos.VerificationResponse submitVerification(
            String userId, AuthDtos.VerificationSubmitRequest request) {
        UserProfile profile = getOrRequireProfile(userId);
        profile.setOwnerVerification(OwnerVerificationStatus.PENDING);
        profileRepository.save(profile);
        VerificationRequest saved = verificationRepository.save(new VerificationRequest(
                userId, request.note(), request.evidenceKey()));
        return toVerificationResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthDtos.VerificationResponse getLatestVerification(String userId) {
        VerificationRequest req = verificationRepository.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VERIFICATION_NOT_FOUND",
                        "No verification request found"));
        return toVerificationResponse(req);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuthDtos.UserSummary> listUsers(UserStatus status, String keyword, Pageable pageable) {
        Pageable safe = boundPageable(pageable);
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<User> page = userRepository.searchUsers(status, kw, safe);
        return PageResponse.from(page.map(u -> toUserSummary(u, getOrRequireProfile(u.getId()))));
    }

    @Transactional
    public AuthDtos.UserSummary updateUserStatus(
            String adminId, String targetUserId, AuthDtos.UserStatusUpdateRequest request, String traceId) {
        User user = findUser(targetUserId);
        user.setStatus(request.status());
        userRepository.save(user);
        if (request.status() == UserStatus.SUSPENDED) {
            refreshTokenRepository.revokeAllForUser(user.getId(), Instant.now());
            writeOutbox("UserSuspended", user.getId(), traceId,
                    Map.of("userId", user.getId(), "status", request.status().name()));
        }
        writeAudit(adminId, "USER_STATUS_" + request.status().name(), user.getId(), request.reason(), traceId);
        return toUserSummary(user, getOrRequireProfile(user.getId()));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuthDtos.VerificationResponse> listVerifications(
            VerificationRequestStatus status, Pageable pageable) {
        Pageable safe = boundPageable(pageable);
        Page<VerificationRequest> page = status != null
                ? verificationRepository.findByStatusOrderByCreatedAtAsc(status, safe)
                : verificationRepository.findAllByOrderByCreatedAtDesc(safe);
        return PageResponse.from(page.map(this::toVerificationResponse));
    }

    @Transactional
    public AuthDtos.VerificationResponse decideVerification(
            String adminId, String verificationId, AuthDtos.VerificationDecisionRequest request, String traceId) {
        VerificationRequest vr = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "VERIFICATION_NOT_FOUND",
                        "Verification request not found"));
        if (vr.getStatus() != VerificationRequestStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE",
                    "Only PENDING verification requests can be decided");
        }
        boolean approved = request.decision() == AuthDtos.VerificationDecision.APPROVE;
        vr.decide(approved ? VerificationRequestStatus.APPROVED : VerificationRequestStatus.REJECTED,
                adminId, request.reason(), Instant.now());
        verificationRepository.save(vr);

        UserProfile profile = getOrRequireProfile(vr.getUserId());
        OwnerVerificationStatus nextVerification = approved
                ? OwnerVerificationStatus.VERIFIED
                : OwnerVerificationStatus.REJECTED;
        profile.setOwnerVerification(nextVerification);
        profileRepository.save(profile);

        if (approved) {
            writeOutbox("OwnerVerified", vr.getUserId(), traceId,
                    Map.of("userId", vr.getUserId(), "status", nextVerification.name()));
        }
        writeAudit(adminId, "VERIFICATION_" + request.decision().name(), vr.getUserId(), request.reason(), traceId);
        return toVerificationResponse(vr);
    }

    @Transactional(readOnly = true)
    public AuthDtos.InternalUserStatusResponse internalUserStatus(String userId) {
        User user = findUser(userId);
        UserProfile profile = getOrRequireProfile(userId);
        return new AuthDtos.InternalUserStatusResponse(
                user.getId(), roleNames(user), user.getStatus(), profile.getOwnerVerification());
    }

    private String issueRefreshToken(String userId, String familyId) {
        String raw = TokenCrypto.generateOpaqueToken();
        refreshTokenRepository.save(new RefreshToken(
                userId, familyId, TokenCrypto.sha256Hex(raw),
                Instant.now().plus(refreshExpirationDays, ChronoUnit.DAYS)));
        return raw;
    }

    private void validatePasswordLength(String password) {
        int byteLen = password == null ? 0 : password.getBytes(StandardCharsets.UTF_8).length;
        if (byteLen < 12 || byteLen > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Password must be between 12 and 72 UTF-8 bytes",
                    List.of(new ApiError.FieldViolation("password", "Password must be 12-72 UTF-8 bytes")));
        }
    }

    private void writeAudit(String actorId, String action, String subjectId, String reason, String traceId) {
        auditLogRepository.save(new AuditLog(actorId, action, subjectId, reason, traceId, null));
    }

    private void writeOutbox(String eventType, String aggregateId, String correlationId, Map<String, Object> payload) {
        try {
            outboxEventRepository.save(new OutboxEvent(
                    eventType, aggregateId, correlationId, objectMapper.writeValueAsString(payload)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox payload", ex);
        }
    }

    private User findUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found"));
    }

    private UserProfile getOrRequireProfile(String userId) {
        return profileRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PROFILE_NOT_FOUND", "Profile not found"));
    }

    private AuthDtos.UserSummary toUserSummary(User user, UserProfile profile) {
        return new AuthDtos.UserSummary(
                user.getId(), user.getEmail(), profile.getDisplayName(),
                roleNames(user), user.getStatus(), profile.getOwnerVerification());
    }

    private List<String> roleNames(User user) {
        return user.getRoles().stream().map(Role::getCode).sorted().toList();
    }

    private AuthDtos.AddressResponse toAddressResponse(UserAddress a) {
        return new AuthDtos.AddressResponse(
                a.getId(), a.getLine1(), a.getCity(), a.getLocality(), a.getPostalCode(), a.getState(), a.getCountry());
    }

    private AuthDtos.VerificationResponse toVerificationResponse(VerificationRequest v) {
        return new AuthDtos.VerificationResponse(
                v.getId(), v.getUserId(), v.getStatus(), v.getNote(), v.getEvidenceKey(),
                v.getReviewedBy(), v.getReviewedAt(), v.getReason(), v.getCreatedAt());
    }

    private Pageable boundPageable(Pageable pageable) {
        int size = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        return PageRequest.of(Math.max(pageable.getPageNumber(), 0), size);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record AuthSession(String accessToken, long expiresIn, String refreshToken, AuthDtos.UserSummary user) {
    }
}
