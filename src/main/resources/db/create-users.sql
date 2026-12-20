-- Login accounts. One user per employee. Password hashes only; the raw password is not stored.
-- Safe to re-run: skips an employee who already has a user row.

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    employee_id   BIGINT       NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (employee_id),
    UNIQUE (email),
    CONSTRAINT fk_users_employee
        FOREIGN KEY (employee_id) REFERENCES employees (id)
);

INSERT INTO users (employee_id, email, password_hash, enabled)
SELECT 1, 'riya.sharma@ems.local', '$2a$10$G9GwzrKH3dg7Mnt1GuxspeooEyC0N1751IQ5QdlngkBwyr86ZhJOy', TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE employee_id = 1);

INSERT INTO users (employee_id, email, password_hash, enabled)
SELECT 3, 'priya.nair@ems.local', '$2a$10$.GEHlVyp1TNb4NaEQCSJ9eR/y3OYPnvX4fL8AFUe5q.2gQGYGaKju', TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE employee_id = 3);

INSERT INTO users (employee_id, email, password_hash, enabled)
SELECT 2, 'arjun.mehta@ems.local', '$2a$10$aesBPVkA6J9tzv5E8jwN.O9650iiQ2BnALFy0yAr696lvxoPXjlli', TRUE
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM users WHERE employee_id = 2);
