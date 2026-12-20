package employee_management_system.dto.response;

import employee_management_system.entity.enums.EmployeeRole;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Who just logged in. The JWT is deliberately absent: it travels only in the HttpOnly cookie,
 * so page JavaScript never sees it.
 */
@Getter
@AllArgsConstructor
public class LoginResponse {
    private final Long employeeId;
    private final String email;
    private final EmployeeRole role;
}
