package com.rento.auth.api;

import com.rento.auth.domain.OwnerVerificationStatus;
import com.rento.auth.domain.UserStatus;
import com.rento.auth.domain.VerificationRequestStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String displayName,
            @NotBlank String password
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(@NotBlank String token, @NotBlank String newPassword) {
    }

    public record UserSummary(
            String id,
            String email,
            String displayName,
            List<String> roles,
            UserStatus status,
            OwnerVerificationStatus ownerVerification
    ) {
    }

    public record LoginResponse(String accessToken, long expiresIn, UserSummary user) {
    }

    public record RefreshResponse(String accessToken, long expiresIn) {
    }

    public record AddressRequest(
            @NotBlank @Size(max = 200) String line1,
            @NotBlank @Size(max = 80) String city,
            @NotBlank @Size(max = 100) String locality,
            @NotBlank @Size(max = 12) String postalCode,
            @NotBlank @Size(max = 80) String state
    ) {
    }

    public record AddressResponse(
            String id, String line1, String city, String locality, String postalCode, String state, String country
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 100) String displayName,
            @Size(max = 20) String phone,
            @NotNull Long version
    ) {
    }

    public record ProfileResponse(
            String id,
            String email,
            String displayName,
            String phone,
            List<String> roles,
            UserStatus status,
            OwnerVerificationStatus ownerVerification,
            Long version,
            List<AddressResponse> addresses
    ) {
    }

    public record VerificationSubmitRequest(@Size(max = 2000) String note, @Size(max = 512) String evidenceKey) {
    }

    public record VerificationResponse(
            String id,
            String userId,
            VerificationRequestStatus status,
            String note,
            String evidenceKey,
            String reviewedBy,
            Instant reviewedAt,
            String reason,
            Instant createdAt
    ) {
    }

    public record UserStatusUpdateRequest(@NotNull UserStatus status, @NotBlank @Size(max = 1000) String reason) {
    }

    public enum VerificationDecision {
        APPROVE,
        REJECT
    }

    public record VerificationDecisionRequest(
            @NotNull VerificationDecision decision,
            @NotBlank @Size(max = 1000) String reason
    ) {
    }

    public record InternalUserStatusResponse(
            String id, List<String> roles, UserStatus status, OwnerVerificationStatus ownerVerification
    ) {
    }
}
