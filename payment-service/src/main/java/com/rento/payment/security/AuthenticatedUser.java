package com.rento.payment.security;

import java.util.List;

public record AuthenticatedUser(String id, List<String> roles) {
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }
}
