package employee_management_system.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import employee_management_system.dto.request.LoginRequest;
import employee_management_system.dto.response.LoginResponse;
import employee_management_system.entity.enums.StatusCode;
import employee_management_system.exception.ApiException;
import employee_management_system.security.AuthUser;
import employee_management_system.security.JwtService;

/** Login: verify email/password through AuthenticationManager, then issue a JWT. */
@Service
public class AuthService {

    /** Token for the Set-Cookie header, kept apart from the body the client can read. */
    public record LoginResult(String token, LoginResponse body) {
    }

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public LoginResult login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
            AuthUser user = (AuthUser) authentication.getPrincipal();
            String token = jwtService.createToken(user);
            LoginResponse body = new LoginResponse(user.getEmployeeId(), user.getUsername(), user.getRole());
            return new LoginResult(token, body);
        } catch (AuthenticationException ex) {
            // Same client-facing message for bad password, unknown email, or disabled account.
            throw new ApiException(StatusCode.AUTHENTICATION_FAILED);
        }
    }
}
