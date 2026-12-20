package employee_management_system.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import employee_management_system.entity.UserAccount;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /** Loads the login and its employee together so role can be read outside a session. */
    @Query("""
            SELECT u FROM UserAccount u
            JOIN FETCH u.employee
            WHERE u.email = :email
            """)
    Optional<UserAccount> findByEmail(@Param("email") String email);
}
