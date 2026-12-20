package employee_management_system.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import employee_management_system.entity.UserAccount;
import employee_management_system.repository.UserAccountRepository;

/** Turns a login email into the principal Spring Security authenticates. */
@Service
public class AccountUserDetailsService implements UserDetailsService {

    private final UserAccountRepository userAccountRepository;

    public AccountUserDetailsService(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        UserAccount account = userAccountRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No login for email: " + email));
        return new AuthUser(
                account.getEmployee().getId(),
                account.getEmail(),
                account.getPasswordHash(),
                account.isEnabled(),
                account.getEmployee().getRole());
    }
}
