package employee_management_system.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import employee_management_system.entity.enums.EmployeeRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Creates and verifies HS256 JWTs.
 * Claims hold identity for later requests; the password never goes into the token.
 */
@Service
public class JwtService {

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    /** Signs a token for the authenticated caller. */
    public String createToken(AuthUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("employeeId", user.getEmployeeId())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    /**
     * Rebuilds AuthUser from the cookie token after signature and expiry checks.
     * Returns null when the token is missing, malformed, expired, or tampered with.
     */
    public AuthUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Long employeeId = claims.get("employeeId", Number.class).longValue();
            String email = claims.getSubject();
            EmployeeRole role = EmployeeRole.valueOf(claims.get("role", String.class));
            // Password is unused after login; empty string satisfies UserDetails.
            return new AuthUser(employeeId, email, "", true, role);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }
}
