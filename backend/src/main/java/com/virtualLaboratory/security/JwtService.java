package com.virtualLaboratory.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

@Service
public class JwtService {
    private final Key signingKey;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-ms:86400000}") long expirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(toBase64(secret)));
        this.expirationMs = expirationMs;
    }

    public String generateToken(UserDetails userDetails) {
        int tokenVersion = userDetails instanceof VlsUserDetails vls ? vls.getTokenVersion() : 0;
        return generateToken(userDetails, tokenVersion);
    }

    public String generateToken(UserDetails userDetails, int tokenVersion) {
        return Jwts.builder()
            .setClaims(Map.of("tv", tokenVersion))
            .setSubject(userDetails.getUsername())
            .setIssuedAt(new Date())
            .setExpiration(new Date(System.currentTimeMillis() + expirationMs))
            .signWith(signingKey, SignatureAlgorithm.HS256)
            .compact();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public Integer extractTokenVersion(String token) {
        Object claim = extractAllClaims(token).get("tv");
        if (claim instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    public Instant extractExpiration(String token) {
        try {
            return extractAllClaims(token).getExpiration().toInstant();
        } catch (ExpiredJwtException ex) {
            return ex.getClaims().getExpiration().toInstant();
        }
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        String username = extractUsername(token);
        if (!username.equals(userDetails.getUsername()) || isTokenExpired(token)) {
            return false;
        }
        if (userDetails instanceof VlsUserDetails vls) {
            Integer tokenVersion = extractTokenVersion(token);
            return tokenVersion != null && tokenVersion == vls.getTokenVersion();
        }
        return true;
    }

    private boolean isTokenExpired(String token) {
        return extractAllClaims(token).getExpiration().before(new Date());
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
            .setSigningKey(signingKey)
            .build()
            .parseClaimsJws(token)
            .getBody();
    }

    private String toBase64(String secret) {
        return java.util.Base64.getEncoder().encodeToString(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
