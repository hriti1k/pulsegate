package com.pulsegate.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${pulsegate.jwt.secret}")
    private String secret;

    @Value("${pulsegate.jwt.expiration-ms}")
    private long expirationMs;

    @jakarta.annotation.PostConstruct
    void validateSecret() { getSigningKey(); }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String email, java.util.UUID sessionId) {
        return Jwts.builder()
                .subject(email)
                .id(sessionId.toString())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    public java.util.UUID extractSessionId(String token) { return java.util.UUID.fromString(Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload().getId()); }

    public boolean isTokenValid(String token) {
        try {
            extractEmail(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
