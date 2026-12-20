package employee_management_system.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;

import employee_management_system.security.AuthCookies;
import employee_management_system.security.CsrfCookieFilter;
import employee_management_system.security.JsonSecurityHandlers;
import employee_management_system.security.JwtAuthenticationFilter;

/**
 * Front door: authenticate only via the HttpOnly JWT cookie set at login, then allow or deny by role.
 * No Basic auth and no Bearer header: the browser cookie is the single credential.
 * More specific matchers must stay above anyRequest /api authenticated.
 * @EnableMethodSecurity turns on @PreAuthorize for own-row checks on services.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String LOGOUT_PATH = "/api/auth/logout";

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JsonSecurityHandlers jsonSecurityHandlers;
    private final AuthCookies authCookies;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            JsonSecurityHandlers jsonSecurityHandlers,
            AuthCookies authCookies) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.jsonSecurityHandlers = jsonSecurityHandlers;
        this.authCookies = authCookies;
    }

    /**
     * Every unsafe request that carries the auth cookie must also send X-XSRF-TOKEN, because the
     * browser attaches the cookie automatically, even on requests a hostile page triggers.
     * Stateless sessions: the JWT inside the cookie carries identity.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Plain handler: the X-XSRF-TOKEN header carries the same raw value the browser reads from the cookie.
        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();

        // Login has no token yet. A request without the auth cookie has no credential to abuse,
        // so skipping it lets authorization answer 401 instead of a misleading CSRF 403.
        RequestMatcher skipCsrf = request ->
                LOGIN_PATH.equals(request.getRequestURI()) || !authCookies.isPresent(request);

        http
                .csrf(csrf -> csrf
                        // httpOnly=false so the React app can read XSRF-TOKEN and echo it in X-XSRF-TOKEN.
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfRequestHandler)
                        .ignoringRequestMatchers(skipCsrf))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/hello").permitAll()
                        .requestMatchers(HttpMethod.POST, LOGIN_PATH, LOGOUT_PATH).permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/employees/delete/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/employees/**").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.GET, "/api/employees/list").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.GET, "/api/departments/*/employees").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.POST, "/api/projects/**").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.DELETE, "/api/projects/**").hasAnyRole("ADMIN", "HR")
                        .requestMatchers(HttpMethod.GET, "/api/projects/*/employees").hasAnyRole("ADMIN", "HR")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jsonSecurityHandlers)
                        .accessDeniedHandler(jsonSecurityHandlers))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // Forces the lazy CSRF token to load so the XSRF-TOKEN cookie is actually sent.
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class);
        return http.build();
    }

    /** Compares a presented password with the BCrypt hash on the user row. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Used by AuthService.login to check email/password through DaoAuthenticationProvider. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }
}
