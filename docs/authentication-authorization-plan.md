# Authentication and authorization in EMS

Implement this in order. Finish and review one task before starting the next. Do not start with JWT. A token is only a way to carry a user you already know how to authenticate and authorize.

Spring Boot 4.1 pulls Spring Security 7.1. The starter artifact is `spring-boot-starter-security`.

## What is already true

- Every API is open. There is no security dependency and no filter chain.
- `employees.role` is `ADMIN`, `HR`, or `EMPLOYEE` (one role per person).
- Riya Sharma (id 1) is `ADMIN`. Priya Nair (id 3) is `HR`. Most other rows are `EMPLOYEE`.
- `Employee.role` is mapped with `@Enumerated(EnumType.STRING)`.
- Controllers only translate HTTP into service calls. They do not know who is calling.

`role` answers **what this person may do**. It does not answer **who is calling**. A request still has no password check, so the role column is never read by a security filter.

## Two facts that stay separate

| Fact | Table | Why it exists |
|---|---|---|
| A person who works here | `employees` | Name, salary, department, manager, **role** |
| A caller who may log in | `users` (new) | Login email, password hash, link to that employee, enabled flag |

The role stays on `employees`. The password does not. Salary and a password hash are different secrets with different readers. A terminated employee can keep a row for history while `users.enabled = false` stops login. Not every employee row needs a login on day one.

Authentication loads a `users` row and checks the password. Authorization then reads `employees.role` for that same person and turns it into a `GrantedAuthority`: `ROLE_ADMIN`, `ROLE_HR`, or `ROLE_EMPLOYEE`.

```text
POST /login (or Authorization: Basic)
    → users.password_hash matches
    → SecurityContext holds Authentication
        principal = that user
        authorities = ROLE_ from employees.role
    → AuthorizationFilter allows or rejects the URL
    → controller runs only if both checks pass
```

## Endpoint rules

These are the rules the later tasks must enforce. `GET /hello` stays public so a liveness check does not need a login.

| Endpoint | ADMIN | HR | EMPLOYEE |
|---|---|---|---|
| `GET /hello` | public | public | public |
| `GET /api/employees/list` | yes | yes | no |
| `POST /api/employees/create` | yes | yes | no |
| `POST /api/employees/update/{id}` | yes | yes | no |
| `DELETE /api/employees/delete/{id}` | yes | no | no |
| `GET /api/employees/{id}/reports` | yes | yes | only if `{id}` is their own employee id |
| `GET /api/employees/{id}/projects` | yes | yes | only if `{id}` is their own employee id |
| `GET /api/departments/list` | yes | yes | yes |
| `GET /api/departments/{id}/employees` | yes | yes | no |
| `GET /api/projects/list` | yes | yes | yes |
| `GET /api/projects/{projectId}/employees` | yes | yes | no |
| `POST` assign, `DELETE` unassign, `POST` transfer | yes | yes | no |

A logged-in employee who fails a role check gets **403**. A request with no valid login gets **401**. Those two codes stay different.

URL rules can express role checks. They cannot express "the path id is my employee id." That second check is resource-level authorization and comes after the role rules work.

---

## Task 1 — Login accounts, no filter yet

Add a `users` table. Do not add Spring Security in this task. The goal is to see login data in MySQL before a filter hides mistakes.

```sql
CREATE TABLE users (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    employee_id   BIGINT       NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (employee_id),
    UNIQUE (email),
    CONSTRAINT fk_users_employee
        FOREIGN KEY (employee_id) REFERENCES employees(id)
);
```

`email` is the login name. Use the employee's email so there is one identifier. `password_hash` stores a BCrypt hash, never the raw password.

Seed **three** accounts, not all 1014:

| Login | Employee | Role already on the employee |
|---|---|---|
| `riya.sharma@ems.local` | 1 | ADMIN |
| `priya.nair@ems.local` | 3 | HR |
| one `EMPLOYEE` you pick | that id | EMPLOYEE |

Hash a known development password in a small Java `BCryptPasswordEncoder` call or a one-off main method, then insert the hash. Do not commit a plaintext password. Do not hand-write a fake hash.

Review before Task 2: three rows exist, each `employee_id` matches, `password_hash` starts with `$2a$` or `$2b$`, and the API is still open because no filter is installed yet.

## Task 2 — Authenticate every API call

Add:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

Adding the starter alone locks every endpoint, including `/hello`, with a generated password in the log. Replace that default with an explicit chain. In Security 7 the gate is a `SecurityFilterChain` bean.

Shape of the configuration (session + HTTP Basic, so curl can send a username and password):

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/hello").permitAll()
            .anyRequest().authenticated())
        .httpBasic(Customizer.withDefaults());
    return http.build();
}
```

CSRF is disabled here so API calls from curl are not rejected for a missing token. That is a learning shortcut for a session-capable chain. Task 6 revisits it before a browser client. Do not treat "CSRF off" as the finished production setting.

`UserDetailsService` loads `users` by email:

1. Find the user or throw `UsernameNotFoundException`.
2. Load the linked employee and map `role` to one authority: `ROLE_` + the enum name.
3. Return a `UserDetails` whose password is `password_hash` and whose username is the email. Put `employeeId` on that principal so Task 4 can compare it to a path id.

Spring's `DaoAuthenticationProvider` (inside `AuthenticationManager`) does the compare. You do not write `if (password.equals(...))`. BCrypt is the `PasswordEncoder` bean. The stored hash includes the salt. The raw password is cleared from `Authentication` after success.

`SecurityContextHolder` then holds that `Authentication` on the request thread. Your `ServiceLoggingAspect` can read it because the aspect runs later on the same thread.

Review before Task 3:

- `GET /hello` → 200 with no credentials.
- `GET /api/employees/list` with no credentials → **401**, and the employee query does not need to be the thing you debug.
- Same list with Priya's Basic credentials → **200**.
- Wrong password → **401**.
- `enabled = false` on Priya's user → **401** even with the right password.

At this point every authenticated user can still call every API. That is expected. Authentication is done. Authorization is not.

## Task 3 — Role checks on URLs

Extend the same `authorizeHttpRequests` block. More specific matchers go **before** `anyRequest().authenticated()`.

```java
.requestMatchers("/hello").permitAll()
.requestMatchers(HttpMethod.DELETE, "/api/employees/delete/**").hasRole("ADMIN")
.requestMatchers(HttpMethod.POST, "/api/employees/**").hasAnyRole("ADMIN", "HR")
.requestMatchers(HttpMethod.GET, "/api/employees/list").hasAnyRole("ADMIN", "HR")
.requestMatchers(HttpMethod.GET, "/api/departments/*/employees").hasAnyRole("ADMIN", "HR")
.requestMatchers(HttpMethod.POST, "/api/projects/**").hasAnyRole("ADMIN", "HR")
.requestMatchers(HttpMethod.DELETE, "/api/projects/**").hasAnyRole("ADMIN", "HR")
.requestMatchers(HttpMethod.GET, "/api/projects/*/employees").hasAnyRole("ADMIN", "HR")
.requestMatchers("/api/**").authenticated()
```

`hasRole("ADMIN")` checks the authority `ROLE_ADMIN`. The `ROLE_` prefix is Spring's convention. Store `ADMIN` in MySQL and add the prefix in `UserDetailsService`, one place only.

Review before Task 4, using the three seeded users:

| Call | ADMIN | HR | EMPLOYEE |
|---|---|---|---|
| `GET /api/employees/list` | 200 | 200 | 403 |
| `DELETE /api/employees/delete/{id}` | allowed | 403 | 403 |
| `GET /api/projects/list` | 200 | 200 | 200 |
| `POST` transfer | 204 or business 404 | same | 403 |

A 403 body should be your existing `ErrorResponse` if you add an `AccessDeniedException` handler. A 401 should not look like a missing employee.

## Task 4 — Resource rule: an employee sees only their own row

`hasRole` cannot compare `{id}` to the logged-in employee. Enable method security and put that rule on the two methods that take an employee id the caller must own.

```java
@EnableMethodSecurity
```

```java
@PreAuthorize("hasAnyRole('ADMIN','HR') or #id == principal.employeeId")
public PageResponse<ProjectResponse> employeeProjects(Long id, SearchedPageQuery pageQuery)
```

Same idea for `employeeReports`. `principal` is the `UserDetails` from Task 2, so it must expose `getEmployeeId()`.

ADMIN and HR still pass via the role. An EMPLOYEE passes only when the path id is their own. Another employee's id is **403**, and the repository method is not the place that hides the row after loading it. The check runs before the method body when method security is on.

Review: as the seeded EMPLOYEE, `GET /api/employees/{theirId}/projects` is 200 and `GET /api/employees/1/projects` is 403. As Priya (HR), both are allowed.

## Task 5 — JWT, only after Tasks 1–4 work

A session cookie is enough for curl. A React app on another origin usually sends `Authorization: Bearer <token>` instead of a session cookie.

JWT here means:

1. Login `POST /api/auth/login` with email and password.
2. `AuthenticationManager` checks the password the same way as Task 2.
3. The server signs a token that contains the email, the role, and an expiry. The signature uses a server secret.
4. Later requests send the token. A filter runs **before** `AuthorizationFilter`, verifies the signature and expiry, and fills `SecurityContext` with the same `Authentication` shape as login.
5. Role rules and `@PreAuthorize` stay. They already read the context. They do not care whether a session or a token filled it.

The token is not encrypted user data. Anyone who has it can read the claims. They cannot change the role without breaking the signature. Expiry and HTTPS are what limit theft. Do not put the password or the salary in the token.

Add this task only after you can explain, without looking it up, why a 401 and a 403 still come from different filters.

## Task 6 — Review before calling it done

Walk the finished design against this list. Change code only where a row fails.

| Topic | What "done" means |
|---|---|
| Password | BCrypt hash in `users`. No plaintext password in source, logs, or the token. |
| Authentication | Unknown user, bad password, and `enabled = false` are all 401. The controller does not run. |
| Authorization | Role matrix above holds. Delete is ADMIN only. |
| Resource rule | EMPLOYEE reads only their own `/projects` and `/reports`. |
| Token | Signature checked, expiry checked, role taken from the token only after the signature is valid. Logout story is explicit: short expiry, or a denylist if you need instant revoke. |
| Endpoints | `/hello` public. Everything under `/api/**` authenticated. New controllers must say which roles apply. |
| CSRF | Disabled only while the client is curl with Basic or a Bearer token. A cookie session used by a browser must not stay CSRF-disabled without a written reason. |
| CORS | React on another origin needs an explicit allowed origin. `*` plus credentials is not that setting. |
| Failures | 401 and 403 use `ErrorResponse`. Stack traces stay off the response. |

## Common mistakes the tasks are designed to avoid

- Checking the password inside `EmployeeService`.
- Comparing passwords with `equals` on a raw string.
- Putting `ROLE_ADMIN` in the `employees.role` column and also prefixing it again.
- Writing role `if` statements in every controller method after the filter chain already has the rule.
- Starting with JWT and debugging a 401 that is really a wrong filter order.
- Letting an EMPLOYEE hit `GET /api/employees/list` because "they are logged in."

## Suggested order of work

1. `users` table and three seeded hashes. API still open.
2. `SecurityFilterChain`, `UserDetailsService`, `PasswordEncoder`. 401 vs 200.
3. Role matchers. 403 vs 200 on the matrix.
4. `@PreAuthorize` on own-id reads.
5. Login token filter, same authorities.
6. Review the table in Task 6.

## Reflection

Priya's password is correct and her employee role is `HR`. She calls `DELETE /api/employees/delete/17`. Which object in the `SecurityContext` does the delete rule read, and why is the HTTP status 403 rather than 401?
