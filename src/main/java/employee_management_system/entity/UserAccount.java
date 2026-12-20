package employee_management_system.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Login account for an employee. The password column stores a BCrypt hash, never the raw password. */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The person this login acts as. One account per employee. */
    @OneToOne
    @JoinColumn(name = "employee_id", nullable = false, unique = true)
    private Employee employee;

    @Column(nullable = false, unique = true)
    private String email;

    /** BCrypt hash. Authentication compares a presented password to this value. */
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** False stops login while the employee row can remain for history. */
    @Column(nullable = false)
    private boolean enabled = true;
}
