package com.rento.auth.security;

import com.rento.auth.domain.Role;
import com.rento.auth.domain.UserStatus;
import com.rento.auth.repo.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class BearerJwtAuthenticationFilter extends OncePerRequestFilter {

    private final Rs256JwtService jwtService;
    private final UserRepository userRepository;

    public BearerJwtAuthenticationFilter(Rs256JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            jwtService.verify(token)
                    .flatMap(principal -> userRepository.findById(principal.id()))
                    .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                    .ifPresent(user -> {
                        List<String> roles = user.getRoles().stream().map(Role::getCode).toList();
                        var auth = new UsernamePasswordAuthenticationToken(
                                new AuthenticatedUser(user.getId(), roles),
                                null,
                                roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList());
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    });
        }
        filterChain.doFilter(request, response);
    }
}
