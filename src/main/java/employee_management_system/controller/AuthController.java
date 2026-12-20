package employee_management_system.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import employee_management_system.dto.request.LoginRequest;
import employee_management_system.dto.response.LoginResponse;
import employee_management_system.security.AuthCookies;
import employee_management_system.service.AuthService;
import jakarta.validation.Valid;

/**
 * Login sets the JWT in an HttpOnly cookie (the only way to authenticate) and returns
 * the user's identity in the body; logout clears the cookie and requires the CSRF header.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthCookies authCookies;

    public AuthController(AuthService authService, AuthCookies authCookies) {
        this.authService = authService;
        this.authCookies = authCookies;
    }

    /** 200 with Set-Cookie. The browser stores the cookie and sends it on every later request. */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookies.create(result.token()).toString())
                .body(result.body());
    }

    /**
     * 204 with an expired cookie. A JWT cannot be recalled before it expires, so this only
     * removes the browser's copy; short token lifetime limits a token that was already copied.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.clear().toString())
                .build();
    }
}
