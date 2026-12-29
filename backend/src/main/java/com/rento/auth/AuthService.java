package com.rento.auth;

import com.rento.api.error.ApiException;
import com.rento.user.User;
import com.rento.user.UserRepository;
import com.rento.user.UserRole;
import com.rento.user.UserStatus;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter loginRateLimiter;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginRateLimiter loginRateLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginRateLimiter = loginRateLimiter;
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        if (request.role() != UserRole.TENANT && request.role() != UserRole.OWNER) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ROLE",
                    "Registration is allowed only for TENANT or OWNER",
                    Map.of("role", "Allowed values are TENANT or OWNER"));
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "EMAIL_EXISTS",
                    "An account with this email already exists",
                    Map.of("email", "Email is already registered"));
        }

        User user = new User(
                request.name().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.role());
        User saved = userRepository.save(user);
        return new AuthResult(UserResponse.from(saved), jwtService.generateToken(saved));
    }

    @Transactional(readOnly = true)
    public AuthResult login(LoginRequest request, String clientIp) {
        String normalizedEmail = normalizeEmail(request.email());
        String rateLimitKey = clientIp + ":" + normalizedEmail;
        if (!loginRateLimiter.tryConsume(rateLimitKey)) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "TOO_MANY_REQUESTS",
                    "Too many login attempts. Please try again later.");
        }

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(existing -> passwordEncoder.matches(request.password(), existing.getPasswordHash()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS",
                        "Invalid email or password"));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_SUSPENDED",
                    "Your account has been suspended");
        }

        loginRateLimiter.reset(rateLimitKey);
        return new AuthResult(UserResponse.from(user), jwtService.generateToken(user));
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(AuthenticatedUser principal) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication is required");
        }
        User user = userRepository.findById(principal.id())
                .filter(existing -> existing.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "Authentication is required"));
        return UserResponse.from(user);
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record AuthResult(UserResponse user, String token) {
    }
}
