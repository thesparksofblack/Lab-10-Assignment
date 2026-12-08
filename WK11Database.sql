CREATE DATABASE campus_atm_db;
USE campus_atm_db;

CREATE TABLE accounts (
  account_id INT PRIMARY KEY AUTO_INCREMENT,
  account_number VARCHAR(20) NOT NULL UNIQUE,
  customer_name VARCHAR(100) NOT NULL,
  pin_hash VARCHAR(255) NOT NULL,
  balance DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE transactions (
  transaction_id BIGINT PRIMARY KEY AUTO_INCREMENT,
  account_id INT NOT NULL,
  transaction_type VARCHAR(20) NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  balance_after DECIMAL(12,2) NOT NULL,
  transaction_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (account_id) REFERENCES accounts(account_id)
);

-- Fictional sample rows (store SHA-256 hex hashes matching PinHasher.sha256(pin))
INSERT INTO accounts (account_number, customer_name, pin_hash, balance)
VALUES
  ('10010001', 'Alex Mercer', '03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4', 250.00),
  ('10010002', 'Jordan Reyes', 'feb673ef1d81b25668339523295d62199f2c724621d33c09c23f6764c8f1173b', 100.00);
  
