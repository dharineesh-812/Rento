package com.rento.auth.api;

import com.rento.auth.domain.UserStatus;
import com.rento.auth.domain.VerificationRequestStatus;
import com.rento.auth.security.AuthenticatedUser;
import com.rento.auth.service.IdentityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminIdentityController {

    private final IdentityService identityService;

    public AdminIdentityController(IdentityService identityService) {
        this.identityService = identityService;
    }

    @GetMapping("/users")
    public PageResponse<AuthDtos.UserSummary> listUsers(
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = 20) Pageable pageable) {
        return identityService.listUsers(status, keyword, pageable);
    }

    @PostMapping("/users/{id}/status")
    public AuthDtos.UserSummary updateUserStatus(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String id,
            @Valid @RequestBody AuthDtos.UserStatusUpdateRequest request,
            HttpServletRequest servletRequest) {
        return identityService.updateUserStatus(
                admin.id(), id, request, GlobalExceptionHandler.traceId(servletRequest));
    }

    @GetMapping("/verifications")
    public PageResponse<AuthDtos.VerificationResponse> listVerifications(
            @RequestParam(required = false) VerificationRequestStatus status,
            @PageableDefault(size = 20) Pageable pageable) {
        return identityService.listVerifications(status, pageable);
    }

    @PostMapping("/verifications/{id}/decision")
    public AuthDtos.VerificationResponse decideVerification(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable String id,
            @Valid @RequestBody AuthDtos.VerificationDecisionRequest request,
            HttpServletRequest servletRequest) {
        return identityService.decideVerification(
                admin.id(), id, request, GlobalExceptionHandler.traceId(servletRequest));
    }
}
