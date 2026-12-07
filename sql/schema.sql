-- Banking Transaction Processing System: schema (MySQL 8+/9)
DROP TABLE IF EXISTS failed_transaction;
DROP TABLE IF EXISTS transaction_audit;
DROP TABLE IF EXISTS transactions;
DROP TABLE IF EXISTS account;
DROP TABLE IF EXISTS customer;

CREATE TABLE customer (
  customer_id BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(100) NOT NULL,
  email       VARCHAR(150) NOT NULL,
  phone       VARCHAR(15),
  created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (customer_id),
  CONSTRAINT uq_customer_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE account (
  account_id  VARCHAR(20)   NOT NULL,
  customer_id BIGINT        NOT NULL,
  balance     DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  status      VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
  created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (account_id),
  CONSTRAINT fk_account_customer FOREIGN KEY (customer_id) REFERENCES customer (customer_id),
  CONSTRAINT chk_account_balance CHECK (balance >= 0),
  CONSTRAINT chk_account_status  CHECK (status IN ('ACTIVE', 'INACTIVE', 'BLOCKED'))
) ENGINE=InnoDB;

-- No FK on source/destination: rejected requests for non-existent accounts must still be recorded.
CREATE TABLE transactions (
  transaction_id      VARCHAR(40)   NOT NULL,
  txn_type            VARCHAR(12)   NOT NULL,
  amount              DECIMAL(15,2) NOT NULL,
  source_account      VARCHAR(20),
  destination_account VARCHAR(20),
  status              VARCHAR(10)   NOT NULL,
  channel             VARCHAR(10),
  created_at          TIMESTAMP(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (transaction_id),
  CONSTRAINT chk_txn_type   CHECK (txn_type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
  CONSTRAINT chk_txn_status CHECK (status IN ('SUCCESS', 'FAILED', 'REJECTED')),
  INDEX idx_txn_source    (source_account, created_at),
  INDEX idx_txn_dest      (destination_account, created_at),
  INDEX idx_txn_type_date (txn_type, created_at),
  INDEX idx_txn_status    (status)
) ENGINE=InnoDB;

CREATE TABLE transaction_audit (
  audit_id       BIGINT       NOT NULL AUTO_INCREMENT,
  transaction_id VARCHAR(40)  NOT NULL,
  event_time     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  thread_name    VARCHAR(60),
  operation      VARCHAR(12),
  result         VARCHAR(10),
  duration_ms    INT,
  message        VARCHAR(255),
  PRIMARY KEY (audit_id),
  CONSTRAINT fk_audit_txn FOREIGN KEY (transaction_id) REFERENCES transactions (transaction_id),
  INDEX idx_audit_txn (transaction_id)
) ENGINE=InnoDB;

CREATE TABLE failed_transaction (
  failed_id      BIGINT       NOT NULL AUTO_INCREMENT,
  transaction_id VARCHAR(40)  NOT NULL,
  error_category VARCHAR(30)  NOT NULL,
  reason         VARCHAR(255) NOT NULL,
  failed_at      TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (failed_id),
  CONSTRAINT uq_failed_txn UNIQUE (transaction_id),
  CONSTRAINT fk_failed_txn FOREIGN KEY (transaction_id) REFERENCES transactions (transaction_id),
  INDEX idx_failed_category (error_category)
) ENGINE=InnoDB;