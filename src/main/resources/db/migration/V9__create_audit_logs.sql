CREATE TABLE audit_logs (
  id BINARY(16) PRIMARY KEY,
  user_id BINARY(16),
  action VARCHAR(255) NOT NULL,
  resource VARCHAR(255) NOT NULL,
  resource_id VARCHAR(255),
  ip_address VARCHAR(45),
  user_agent VARCHAR(1000),
  created_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_audit_user_time ON audit_logs(user_id, created_at);
