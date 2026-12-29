package com.rento.auth;

import com.rento.user.UserRole;

public record AuthenticatedUser(Long id, String email, String name, UserRole role) {
}
