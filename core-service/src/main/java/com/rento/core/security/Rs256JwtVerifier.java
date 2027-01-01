package com.rento.core.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class Rs256JwtVerifier {

    private final PublicKey publicKey;
    private final String issuer;
    private final String audience;

    public Rs256JwtVerifier(
            @Value("${rento.auth.public-key-path:}") String publicKeyPath,
            @Value("${rento.auth.issuer:rento-auth}") String issuer,
            @Value("${rento.auth.audience:rento-api}") String audience) {
        this.issuer = issuer;
        this.audience = audience;
        this.publicKey = StringUtils.hasText(publicKeyPath) ? loadPublicKey(Path.of(publicKeyPath)) : null;
    }

    public Optional<AuthenticatedUser> verify(String token) {
        if (publicKey == null || !StringUtils.hasText(token)) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(publicKey)
                    .requireIssuer(issuer)
                    .requireAudience(audience)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            return Optional.of(new AuthenticatedUser(
                    claims.getSubject(),
                    roles == null ? List.of() : List.copyOf(roles)));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private PublicKey loadPublicKey(Path path) {
        try {
            String pem = Files.readString(path)
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] der = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load RS256 public key from " + path, ex);
        }
    }
}
