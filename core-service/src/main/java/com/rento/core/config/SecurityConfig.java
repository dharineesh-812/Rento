package com.rento.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rento.core.api.ApiError;
import com.rento.core.api.GlobalExceptionHandler;
import com.rento.core.security.BearerJwtFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            BearerJwtFilter jwtFilter,
            ObjectMapper objectMapper) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) ->
                                writeError(req, res, objectMapper, 401, "UNAUTHORIZED", "Authentication is required"))
                        .accessDeniedHandler((req, res, e) ->
                                writeError(req, res, objectMapper, 403, "FORBIDDEN",
                                        "You do not have permission to perform this action")))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/api/v1/core/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/categories",
                                "/api/v1/categories/*",
                                "/api/v1/assets",
                                "/api/v1/assets/*/availability",
                                "/api/v1/assets/*/images/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/assets/mine", "/api/v1/assets/favorites")
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/assets/*").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .build();
    }

    private void writeError(
            HttpServletRequest req, HttpServletResponse res, ObjectMapper mapper,
            int status, String code, String message) throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(res.getWriter(),
                new ApiError(code, message, status, GlobalExceptionHandler.traceId(req), List.of()));
    }
}
