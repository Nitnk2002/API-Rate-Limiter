CREATE TABLE rate_limit_rules (
  id BINARY(16) PRIMARY KEY,
  project_id BINARY(16) NOT NULL,
  name VARCHAR(255) NOT NULL,
  key_pattern VARCHAR(255),
  limit_per_window INT NOT NULL,
  window_seconds INT NOT NULL,
  algorithm VARCHAR(50) NOT NULL,
  is_active BOOLEAN DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_rules_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE
);
CREATE INDEX idx_rules_project_id ON rate_limit_rules(project_id);
