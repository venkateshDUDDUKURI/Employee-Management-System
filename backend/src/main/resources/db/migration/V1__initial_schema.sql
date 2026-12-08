CREATE TABLE departments (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(500),
  created_at TIMESTAMP(6) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL,
  version BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE employees (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  employee_code VARCHAR(30) NOT NULL UNIQUE,
  first_name VARCHAR(80) NOT NULL,
  last_name VARCHAR(80) NOT NULL,
  email VARCHAR(254) NOT NULL UNIQUE,
  phone VARCHAR(30),
  job_title VARCHAR(100) NOT NULL,
  department_id BIGINT NOT NULL,
  hire_date DATE NOT NULL,
  salary DECIMAL(12,2) NOT NULL CHECK (salary >= 0),
  status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE','INACTIVE','ARCHIVED')),
  created_at TIMESTAMP(6) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL,
  version BIGINT NOT NULL,
  FOREIGN KEY (department_id) REFERENCES departments(id),
  INDEX ix_employee_department (department_id),
  INDEX ix_employee_status (status),
  INDEX ix_employee_last_name (last_name),
  INDEX ix_employee_hire (hire_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE users (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(254) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN','HR','EMPLOYEE')),
  enabled BOOLEAN NOT NULL,
  employee_id BIGINT UNIQUE,
  must_change_password BOOLEAN NOT NULL,
  token_version BIGINT NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  updated_at TIMESTAMP(6) NOT NULL,
  version BIGINT NOT NULL,
  CHECK (role <> 'EMPLOYEE' OR employee_id IS NOT NULL),
  FOREIGN KEY (employee_id) REFERENCES employees(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE refresh_tokens (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  token_hash CHAR(64) NOT NULL UNIQUE,
  family_id VARCHAR(36) NOT NULL,
  expires_at TIMESTAMP(6) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  revoked_at TIMESTAMP(6),
  replaced_by_id BIGINT,
  FOREIGN KEY (user_id) REFERENCES users(id),
  FOREIGN KEY (replaced_by_id) REFERENCES refresh_tokens(id),
  INDEX ix_refresh_user (user_id),
  INDEX ix_refresh_expiry (expires_at),
  INDEX ix_refresh_family (family_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE audit_logs (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  actor_user_id BIGINT,
  action VARCHAR(50) NOT NULL,
  entity_type VARCHAR(50) NOT NULL,
  entity_id BIGINT,
  summary VARCHAR(500) NOT NULL,
  request_id VARCHAR(64) NOT NULL,
  created_at TIMESTAMP(6) NOT NULL,
  FOREIGN KEY (actor_user_id) REFERENCES users(id),
  INDEX ix_audit_created (created_at),
  INDEX ix_audit_entity (entity_type, entity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE application_locks (
  name VARCHAR(40) PRIMARY KEY,
  counter BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO application_locks (name) VALUES ('account-state'), ('employee-code');
