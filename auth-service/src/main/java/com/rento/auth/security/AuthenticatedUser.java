package com.rento.auth.security;

import java.util.List;

public record AuthenticatedUser(String id, List<String> roles) {
}
