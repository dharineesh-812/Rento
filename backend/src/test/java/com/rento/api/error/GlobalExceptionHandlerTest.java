package com.rento.api.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handlesAuthenticationExceptionWithConsistentShape() {
        ResponseEntity<ApiError> response = handler.handleAuthentication(new BadCredentialsException("bad"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("UNAUTHORIZED");
        assertThat(response.getBody().fieldErrors()).isEmpty();
    }

    @Test
    void handlesAccessDeniedExceptionWithConsistentShape() {
        ResponseEntity<ApiError> response = handler.handleAccessDenied(new AccessDeniedException("denied"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("FORBIDDEN");
        assertThat(response.getBody().fieldErrors()).isEmpty();
    }

    @Test
    void handlesUnexpectedExceptionWithoutLeakingDetails() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(new RuntimeException("secret stack detail"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().message()).doesNotContain("secret stack detail");
        assertThat(response.getBody().fieldErrors()).isEmpty();
    }
}
