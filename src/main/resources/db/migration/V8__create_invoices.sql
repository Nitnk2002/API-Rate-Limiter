CREATE TABLE invoices (
  id BINARY(16) PRIMARY KEY,
  user_id BINARY(16) NOT NULL,
  stripe_invoice_id VARCHAR(255) UNIQUE NOT NULL,
  amount INT NOT NULL,
  currency VARCHAR(10) NOT NULL,
  status VARCHAR(20) NOT NULL,
  pdf_url VARCHAR(1000),
  period_start DATETIME(6) NOT NULL,
  period_end DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_invoices_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
