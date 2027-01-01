package com.rento.auth.api;

import com.rento.auth.security.AuthenticatedUser;
import com.rento.auth.service.IdentityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
public class UserProfileController {

    private final IdentityService identityService;

    public UserProfileController(IdentityService identityService) {
        this.identityService = identityService;
    }

    @GetMapping
    public AuthDtos.ProfileResponse getProfile(@AuthenticationPrincipal AuthenticatedUser principal) {
        return identityService.getProfile(principal.id());
    }

    @PatchMapping
    public AuthDtos.ProfileResponse updateProfile(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AuthDtos.UpdateProfileRequest request) {
        return identityService.updateProfile(principal.id(), request);
    }

    @PostMapping("/addresses")
    public ResponseEntity<AuthDtos.AddressResponse> addAddress(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AuthDtos.AddressRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(identityService.addAddress(principal.id(), request));
    }

    @DeleteMapping("/addresses/{id}")
    public ResponseEntity<Void> deleteAddress(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable String id) {
        identityService.deleteAddress(principal.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verification")
    public ResponseEntity<AuthDtos.VerificationResponse> submitVerification(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AuthDtos.VerificationSubmitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(identityService.submitVerification(principal.id(), request));
    }

    @GetMapping("/verification")
    public AuthDtos.VerificationResponse getLatestVerification(@AuthenticationPrincipal AuthenticatedUser principal) {
        return identityService.getLatestVerification(principal.id());
    }
}
