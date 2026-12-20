package employee_management_system.security;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Builds, clears, and reads the cookie that carries the JWT for browser clients.
 * HttpOnly keeps the token out of reach of page JavaScript, so an XSS bug cannot steal it.
 */
@Component
public class AuthCookies {

    private final String cookieName;
    private final boolean secure;
    private final String sameSite;
    private final long maxAgeMs;

    public AuthCookies(
            @Value("${app.auth.cookie-name}") String cookieName,
            @Value("${app.auth.cookie-secure}") boolean secure,
            @Value("${app.auth.cookie-same-site}") String sameSite,
            @Value("${app.jwt.expiration-ms}") long maxAgeMs) {
        this.cookieName = cookieName;
        this.secure = secure;
        this.sameSite = sameSite;
        this.maxAgeMs = maxAgeMs;
    }

    /** Cookie that lives as long as the token inside it. */
    public ResponseCookie create(String token) {
        return base(token).maxAge(Duration.ofMillis(maxAgeMs)).build();
    }

    /** Expired cookie with the same name, path, and flags; the browser deletes it on receipt. */
    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    /** Token from the auth cookie, or null when the request has none. */
    public String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    /** True when the request carries the auth cookie, which is when CSRF protection matters. */
    public boolean isPresent(HttpServletRequest request) {
        String token = read(request);
        return token != null && !token.isBlank();
    }

    /** Path "/" so the cookie is sent to every API route; set and clear must use identical attributes. */
    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path("/");
    }
}
