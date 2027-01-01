package com.rento.auth.api;

import com.rento.auth.security.AuthenticatedUser;
import com.rento.auth.security.TokenCrypto;
import com.rento.auth.service.IdentityService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final IdentityService identityService;
    private final String refreshCookieName;
    private final String csrfCookieName;
    private final boolean cookieSecure;
    private final long refreshExpirationDays;
    private final String allowedOrigin;

    public AuthController(
            IdentityService identityService,
            @Value("${rento.auth.refresh-cookie-name:rento_refresh}") String refreshCookieName,
            @Value("${rento.auth.csrf-cookie-name:XSRF-TOKEN}") String csrfCookieName,
            @Value("${rento.auth.cookie-secure:false}") boolean cookieSecure,
            @Value("${rento.auth.refresh-expiration-days:7}") long refreshExpirationDays,
            @Value("${rento.auth.allowed-origin:http://localhost:5173}") String allowedOrigin) {
        this.identityService = identityService;
        this.refreshCookieName = refreshCookieName;
        this.csrfCookieName = csrfCookieName;
        this.cookieSecure = cookieSecure;
        this.refreshExpirationDays = refreshExpirationDays;
        this.allowedOrigin = allowedOrigin;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthDtos.UserSummary> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(identityService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.LoginResponse> login(
            @Valid @RequestBody AuthDtos.LoginRequest request,
            HttpServletRequest servletRequest) {
        String ip = servletRequest.getRemoteAddr() == null ? "unknown" : servletRequest.getRemoteAddr();
        IdentityService.AuthSession session = identityService.login(request, ip);
        String csrfToken = TokenCrypto.generateOpaqueToken();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken()).toString())
                .header(HttpHeaders.SET_COOKIE, buildCsrfCookie(csrfToken).toString())
                .body(new AuthDtos.LoginResponse(session.accessToken(), session.expiresIn(), session.user()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthDtos.RefreshResponse> refresh(HttpServletRequest request) {
        enforceOriginAndCsrf(request);
        String rawRefresh = readCookie(request, refreshCookieName).orElse(null);
        IdentityService.AuthSession session = identityService.refresh(rawRefresh);
        String csrfToken = TokenCrypto.generateOpaqueToken();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(session.refreshToken()).toString())
                .header(HttpHeaders.SET_COOKIE, buildCsrfCookie(csrfToken).toString())
                .body(new AuthDtos.RefreshResponse(session.accessToken(), session.expiresIn()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        enforceOriginAndCsrf(request);
        readCookie(request, refreshCookieName).ifPresent(identityService::logout);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString())
                .header(HttpHeaders.SET_COOKIE, clearCsrfCookie().toString())
                .build();
    }

    @GetMapping("/me")
    public AuthDtos.UserSummary me(@AuthenticationPrincipal AuthenticatedUser principal) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required");
        }
        return identityService.getUserSummary(principal.id());
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest request) {
        identityService.forgotPassword(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        identityService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    private void enforceOriginAndCsrf(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null && !origin.isBlank() && !origin.equals(allowedOrigin)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "INVALID_ORIGIN", "Origin not allowed");
        }
        String csrfCookie = readCookie(request, csrfCookieName).orElse("");
        String csrfHeader = Optional.ofNullable(request.getHeader("X-CSRF-TOKEN"))
                .orElse(Optional.ofNullable(request.getHeader("X-XSRF-TOKEN")).orElse(""));
        if (csrfCookie.isBlank() || csrfHeader.isBlank() || !csrfCookie.equals(csrfHeader)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CSRF_INVALID", "Missing or invalid CSRF token");
        }
    }

    private Optional<String> readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue).findFirst();
    }

    private ResponseCookie buildRefreshCookie(String value) {
        return ResponseCookie.from(refreshCookieName, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ofDays(refreshExpirationDays))
                .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(refreshCookieName, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(Duration.ZERO)
                .build();
    }

    private ResponseCookie buildCsrfCookie(String value) {
        return ResponseCookie.from(csrfCookieName, value)
                .httpOnly(false)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofDays(refreshExpirationDays))
                .build();
    }

    private ResponseCookie clearCsrfCookie() {
        return ResponseCookie.from(csrfCookieName, "")
                .httpOnly(false)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }
}
