package employee_management_system.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import employee_management_system.entity.enums.EmployeeRole;

/**
 * The logged-in caller stored in the SecurityContext.
 * employeeId is here so a later rule can compare a path id with this person.
 */
public class AuthUser implements UserDetails {

    private final Long employeeId;
    private final String email;
    private final String passwordHash;
    private final boolean enabled;
    private final EmployeeRole role;

    public AuthUser(Long employeeId, String email, String passwordHash, boolean enabled, EmployeeRole role) {
        this.employeeId = employeeId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.role = role;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    /** Role without the ROLE_ prefix; used when writing JWT claims. */
    public EmployeeRole getRole() {
        return role;
    }

    /** Spring role checks expect the ROLE_ prefix. The database stores ADMIN, HR, or EMPLOYEE. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
