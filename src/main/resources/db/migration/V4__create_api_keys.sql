CREATE TABLE api_keys (
  id BINARY(16) PRIMARY KEY,
  user_id BINARY(16) NOT NULL,
  project_id BINARY(16) NOT NULL,
  name VARCHAR(255) NOT NULL,
  key_prefix VARCHAR(50) NOT NULL,
  key_hash VARCHAR(255) UNIQUE NOT NULL,
  rate_limit_override INT,
  is_active BOOLEAN DEFAULT TRUE,
  expires_at DATETIME(6),
  last_used_at DATETIME(6),
  request_count BIGINT DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_keys_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_keys_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE
);
CREATE INDEX idx_keys_user_id ON api_keys(user_id);
CREATE INDEX idx_keys_project_id ON api_keys(project_id);
CREATE INDEX idx_keys_hash ON api_keys(key_hash);
