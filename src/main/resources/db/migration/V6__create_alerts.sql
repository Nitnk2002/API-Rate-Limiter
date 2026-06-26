CREATE TABLE alerts (
  id BINARY(16) PRIMARY KEY,
  user_id BINARY(16) NOT NULL,
  project_id BINARY(16) NOT NULL,
  type VARCHAR(50) NOT NULL,
  threshold INT NOT NULL,
  webhook_url VARCHAR(1000),
  email_enabled BOOLEAN DEFAULT TRUE,
  is_active BOOLEAN DEFAULT TRUE,
  last_triggered_at DATETIME(6),
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_alerts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_alerts_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE
);
