CREATE TABLE webhook_deliveries (
  id BINARY(16) PRIMARY KEY,
  alert_id BINARY(16) NOT NULL,
  url VARCHAR(1000) NOT NULL,
  payload JSON,
  status VARCHAR(20) NOT NULL,
  attempts INT DEFAULT 0,
  response_status INT,
  response_body TEXT,
  next_retry_at DATETIME(6),
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_webhook_alert FOREIGN KEY (alert_id) REFERENCES alerts(id) ON DELETE CASCADE
);
CREATE INDEX idx_webhook_status_retry ON webhook_deliveries(status, next_retry_at);
