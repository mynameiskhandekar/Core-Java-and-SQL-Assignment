# ER Diagram

```mermaid
erDiagram
    CUSTOMER ||--o{ ACCOUNT : owns
    TRANSACTIONS ||--o{ TRANSACTION_AUDIT : "audited by"
    TRANSACTIONS ||--o| FAILED_TRANSACTION : "may have"
    ACCOUNT ||--o{ TRANSACTIONS : "source/destination (logical link)"

    CUSTOMER {
        bigint customer_id PK
        varchar name
        varchar email UK
        varchar phone
    }
    ACCOUNT {
        varchar account_id PK
        bigint customer_id FK
        decimal balance "CHECK >= 0"
        varchar status
    }
    TRANSACTIONS {
        varchar transaction_id PK
        varchar txn_type
        decimal amount
        varchar source_account
        varchar destination_account
        varchar status
        timestamp created_at
    }
    TRANSACTION_AUDIT {
        bigint audit_id PK
        varchar transaction_id FK
        timestamp event_time
        varchar thread_name
        int duration_ms
    }
    FAILED_TRANSACTION {
        bigint failed_id PK
        varchar transaction_id FK
        varchar error_category
        varchar reason
    }
```