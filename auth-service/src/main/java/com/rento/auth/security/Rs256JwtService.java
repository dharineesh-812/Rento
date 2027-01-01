package com.rento.auth.security;

import com.rento.auth.domain.Role;
import com.rento.auth.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class Rs256JwtService {

    private static final Logger log = LoggerFactory.getLogger(Rs256JwtService.class);

    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final String issuer;
    private final String audience;
    private final long accessExpirationSeconds;

    public Rs256JwtService(
            @Value("${rento.auth.private-key-path:}") String privateKeyPath,
            @Value("${rento.auth.public-key-path:}") String publicKeyPath,
            @Value("${rento.auth.issuer:rento-auth}") String issuer,
            @Value("${rento.auth.audience:rento-api}") String audience,
            @Value("${rento.auth.access-expiration-seconds:600}") long accessExpirationSeconds) {
        this.issuer = issuer;
        this.audience = audience;
        this.accessExpirationSeconds = accessExpirationSeconds;

        if (StringUtils.hasText(privateKeyPath) && StringUtils.hasText(publicKeyPath)) {
            this.privateKey = loadPrivateKey(Path.of(privateKeyPath));
            this.publicKey = loadPublicKey(Path.of(publicKeyPath));
        } else {
            try {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048);
                KeyPair pair = generator.generateKeyPair();
                this.privateKey = pair.getPrivate();
                this.publicKey = pair.getPublic();
                log.warn("JWT_PRIVATE_KEY_PATH/JWT_PUBLIC_KEY_PATH not set; using ephemeral RS256 key pair");
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to generate RSA key pair", ex);
            }
        }
    }

    public String issueAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(accessExpirationSeconds);
        List<String> roles = user.getRoles().stream().map(Role::getCode).sorted().toList();

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(user.getId())
                .issuer(issuer)
                .audience().add(audience).and()
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    public Optional<AuthenticatedUser> verify(String token) {
        if (!StringUtils.hasText(token)) {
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

    public long getAccessExpirationSeconds() {
        return accessExpirationSeconds;
    }

    private PrivateKey loadPrivateKey(Path path) {
        try {
            String pem = Files.readString(path)
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] der = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load RS256 private key from " + path, ex);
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
