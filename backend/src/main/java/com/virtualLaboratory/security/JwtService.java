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
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
        Map<String, Object> claims = new HashMap<>();
        claims.put("tv", tokenVersion);
        if (userDetails instanceof VlsUserDetails vls) {
            claims.put("uid", vls.getUserId());
            if (vls.getCollegeId() != null) {
                claims.put("cid", vls.getCollegeId());
            }
            if (vls.getBaseRole() != null) {
                claims.put("role", vls.getBaseRole().name());
            }
            claims.put("coordDeptIds", List.copyOf(vls.getCoordinatorDepartmentIds()));
        } else {
            claims.put("coordDeptIds", List.of());
        }

        return Jwts.builder()
            .setClaims(claims)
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
        return extractIntegerClaim(token, "tv");
    }

    public Long extractUserId(String token) {
        return extractLongClaim(token, "uid");
    }

    public Long extractCollegeId(String token) {
        return extractLongClaim(token, "cid");
    }

    public String extractRole(String token) {
        Object claim = extractAllClaims(token).get("role");
        return claim != null ? claim.toString() : null;
    }

    public List<Long> extractCoordinatorDepartmentIds(String token) {
        Object claim = extractAllClaims(token).get("coordDeptIds");
        if (claim instanceof Collection<?> col) {
            return col.stream()
                .filter(Number.class::isInstance)
                .map(n -> ((Number) n).longValue())
                .toList();
        }
        return List.of();
    }

    public Instant extractExpiration(String token) {
        try {
            return extractAllClaims(token).getExpiration().toInstant();
        } catch (ExpiredJwtException ex) {
            return ex.getClaims().getExpiration().toInstant();
        }
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        Claims claims = extractAllClaims(token);
        String username = claims.getSubject();
        if (username == null || !username.equalsIgnoreCase(userDetails.getUsername())
            || claims.getExpiration().before(new Date())) {
            return false;
        }
        if (userDetails instanceof VlsUserDetails vls) {
            if (!vls.isEnabled()) {
                return false;
            }
            Integer tokenVersion = asInteger(claims.get("tv"));
            if (tokenVersion == null || tokenVersion != vls.getTokenVersion()) {
                return false;
            }
            Long claimCollegeId = asLong(claims.get("cid"));
            if (!Objects.equals(claimCollegeId, vls.getCollegeId())) {
                return false;
            }
            Long claimUserId = asLong(claims.get("uid"));
            if (claimUserId != null && !Objects.equals(claimUserId, vls.getUserId())) {
                return false;
            }
            Object claimRole = claims.get("role");
            if (claimRole != null && vls.getBaseRole() != null
                && !claimRole.toString().equals(vls.getBaseRole().name())) {
                return false;
            }
        }
        return true;
    }

    private Integer extractIntegerClaim(String token, String name) {
        return asInteger(extractAllClaims(token).get(name));
    }

    private Long extractLongClaim(String token, String name) {
        return asLong(extractAllClaims(token).get(name));
    }

    private Integer asInteger(Object claim) {
        return claim instanceof Number number ? number.intValue() : null;
    }

    private Long asLong(Object claim) {
        return claim instanceof Number number ? number.longValue() : null;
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
