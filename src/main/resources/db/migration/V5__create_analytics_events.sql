CREATE TABLE analytics_events (
  id BINARY(16) PRIMARY KEY,
  project_id BINARY(16) NOT NULL,
  user_id BINARY(16) NOT NULL,
  api_key_id BINARY(16),
  rule_id BINARY(16),
  endpoint VARCHAR(500) NOT NULL,
  method VARCHAR(10) NOT NULL,
  status_code INT NOT NULL,
  response_time_ms BIGINT,
  is_throttled BOOLEAN DEFAULT FALSE,
  client_ip VARCHAR(45),
  user_agent VARCHAR(1000),
  timestamp DATETIME(6) NOT NULL,
  CONSTRAINT fk_analytics_project FOREIGN KEY (project_id) REFERENCES projects(id) ON DELETE CASCADE
);
CREATE INDEX idx_analytics_project_time ON analytics_events(project_id, timestamp);
CREATE INDEX idx_analytics_user_time ON analytics_events(user_id, timestamp);
