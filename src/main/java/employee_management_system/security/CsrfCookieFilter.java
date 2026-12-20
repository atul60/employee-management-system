package employee_management_system.security;

import java.io.IOException;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Spring creates the CSRF token lazily, so the XSRF-TOKEN cookie would never reach the browser
 * until something reads the token. Reading it here writes the cookie on the response.
 * Not a Spring bean on purpose: it is added to the security chain only, not registered twice.
 */
public class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            // Rendering the value is what triggers loading the token and setting the cookie.
            csrfToken.getToken();
        }
        filterChain.doFilter(request, response);
    }
}
