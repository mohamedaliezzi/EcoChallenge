package com.ecochallenge.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Utilitaire JWT : signature HS256, expiration, identifiant unique (jti),
 * émetteur (iss) et version de jeton (tv) permettant la révocation globale.
 */
@Component
public class JwtUtil {
    private static final String ISSUER = "ecochallenge";
    private final Key key;
    private final long expirationMs;
    private final SecureRandom secureRandom = new SecureRandom();

    public JwtUtil(@Value("${app.jwt.secret:}") String secret, @Value("${app.jwt.expiration-ms}") long expirationMs) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT secret is missing. Set JWT_SECRET (min 32 characters).");
        }
        if (secret.length() < 32) {
            throw new IllegalStateException("JWT secret is too weak. Use at least 32 characters.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /** Conservé pour compatibilité avec les appelants/tests historiques (version 1). */
    public String generateToken(String email) {
        return generateToken(email, 1);
    }

    public String generateToken(String email, int tokenVersion) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .setId(UUID.randomUUID().toString())
                .setIssuer(ISSUER)
                .setSubject(email)
                .setIssuedAt(now)
                .setExpiration(exp)
                .claim("tv", tokenVersion)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractEmail(String token) {
        return claims(token).getSubject();
    }

    public String extractJti(String token) {
        return claims(token).getId();
    }

    public int extractTokenVersion(String token) {
        Object tv = claims(token).get("tv");
        if (tv == null) return 1; // jetons émis avant la versionnage
        return ((Number) tv).intValue();
    }

    public Date extractExpiration(String token) {
        return claims(token).getExpiration();
    }

    public long getExpirationMs() { return expirationMs; }

    public boolean isValid(String token) {
        try {
            Claims c = claims(token);
            return ISSUER.equals(c.getIssuer()) && c.getSubject() != null && c.getId() != null;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims claims(String token) {
        return Jwts.parserBuilder().setSigningKey(key).requireIssuer(ISSUER)
                .build().parseClaimsJws(token).getBody();
    }

    /** Génère un secret aléatoire de 256 bits encodé en Base64URL (refresh token / reset token). */
    public String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Empreinte SHA-256 hexadécimale : aucun token en clair n'est persisté. */
    public static String sha256Hex(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
