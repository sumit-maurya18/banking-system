
# Database Design Specification

## 1. Overview

The Banking System uses PostgreSQL as its relational database.

The database contains nine tables:

1. `users`
2. `customers`
3. `accounts`
4. `transactions`
5. `transaction_audit`
6. `failed_transactions`
7. `security_events`
8. `idempotency_records`
9. `simulation_runs`

---

## 2. Database Table Specifications

### 2.1 USERS

Stores authentication and authorization information.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| user_id | BIGINT | Primary Key, Identity |
| email | VARCHAR(150) | NOT NULL, UNIQUE |
| password_hash | VARCHAR(255) | NOT NULL |
| role | VARCHAR(20) | NOT NULL |
| status | VARCHAR(20) | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Enums:**
- role: CUSTOMER, ADMIN
- status: ACTIVE, INACTIVE, BLOCKED

**Note:**
- Passwords must be stored as secure hashes, never plaintext.
- Admin users do not require customer profiles.
- Email is unique to prevent duplicate user identities.

### 2.2 CUSTOMERS

Stores customer profile information.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| customer_id | BIGINT | Primary Key, Identity |
| user_id | BIGINT | Foreign Key, UNIQUE, NOT NULL |
| full_name | VARCHAR(100) | NOT NULL |
| phone_number | VARCHAR(15) | NOT NULL, UNIQUE |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Note:**
- Each customer profile belongs to exactly one user.
- A user can have zero or one customer profile.
- Admin users do not need customer profiles.

### 2.3 ACCOUNTS

Stores bank account information and current balances.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| account_id | BIGINT | Primary Key, Identity |
| account_number | VARCHAR(20) | NOT NULL, UNIQUE |
| customer_id | BIGINT | Foreign Key, NOT NULL |
| account_type | VARCHAR(20) | NOT NULL |
| balance | NUMERIC(19,2) | NOT NULL, DEFAULT 0, CHECK >= 0 |
| status | VARCHAR(20) | NOT NULL |
| version | BIGINT | NOT NULL, DEFAULT 0 |
| created_at | TIMESTAMPTZ | NOT NULL |
| updated_at | TIMESTAMPTZ | NOT NULL |

**Enums:**
- account_type: SAVINGS, CURRENT
- status: ACTIVE, INACTIVE, FROZEN, CLOSED

**Note:**
- `NUMERIC(19,2)` provides exact decimal precision for monetary values.
- Java uses `BigDecimal` for monetary calculations.
- `version` supports optimistic locking through JPA's `@Version`.
- Account balances must never become negative.
- Only active accounts can perform financial operations.

### 2.4 TRANSACTIONS

Stores the primary record of every transaction request.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| id | BIGINT | Primary Key, Identity |
| transaction_id | VARCHAR(50) | NOT NULL, UNIQUE |
| source_account_id | BIGINT | Foreign Key, Nullable |
| destination_account_id | BIGINT | Foreign Key, Nullable |
| transaction_type | VARCHAR(20) | NOT NULL |
| amount | NUMERIC(19,2) | NOT NULL, CHECK > 0 |
| status | VARCHAR(20) | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |
| completed_at | TIMESTAMPTZ | Nullable |

**Enums:**
- transaction_type: DEPOSIT, WITHDRAWAL, TRANSFER
- status: PENDING, SUCCESS, FAILED, REJECTED

**Transaction-specific rules:**

| Transaction Type | Source Account | Destination Account |
|---|---|---|
| DEPOSIT | NULL | NOT NULL |
| WITHDRAWAL | NOT NULL | NULL |
| TRANSFER | NOT NULL | NOT NULL |

**Additional constraints:**

- A transfer cannot use the same source and destination account unless its status is `REJECTED`.
- Transaction-specific source and destination account requirements are enforced through database CHECK constraints.
- Transaction amounts must be greater than zero.

**Note:**
- `id` is the internal database primary key.
- `transaction_id` is the server-generated unique transaction identifier.
- `transaction_id` is separate from the client-supplied idempotency key.
- Idempotency is managed through the `idempotency_records` table.
- The transaction status represents the final processing outcome or current processing state.
- Rejected transfers are retained as transaction records for failure tracking and auditing.

### 2.5 TRANSACTION_AUDIT

Stores the processing history of transactions.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| audit_id | BIGINT | Primary Key, Identity |
| transaction_record_id | BIGINT | Foreign Key, NOT NULL |
| event_type | VARCHAR(50) | NOT NULL |
| thread_name | VARCHAR(100) | Nullable |
| operation | VARCHAR(100) | NOT NULL |
| result | VARCHAR(20) | NOT NULL |
| duration_ms | BIGINT | Nullable, CHECK >= 0 |
| message | VARCHAR(255) | Nullable |
| created_at | TIMESTAMPTZ | NOT NULL |

**Note:**
- One transaction can have multiple audit records.
- Audit records capture relevant processing events.
- `transaction_record_id` references `transactions.id`.
- Audit history helps investigate transaction failures and processing behavior.

### 2.6 FAILED_TRANSACTIONS

Stores structured information about unsuccessful transactions.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| failure_id | BIGINT | Primary Key, Identity |
| transaction_record_id | BIGINT | Foreign Key, UNIQUE, NOT NULL |
| error_category | VARCHAR(50) | NOT NULL |
| failure_reason | VARCHAR(255) | NOT NULL |
| failure_stage | VARCHAR(50) | NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL |

**Note:**

- A transaction can have zero or one failure record.
- The unique constraint on `transaction_record_id` prevents duplicate failure records.
- Rejected transfer operations are persisted in this table.
- Failure details include error category, failure reason, and failure stage.
- Transfer rejection categories include `INSUFFICIENT_BALANCE`, `ACCOUNT_STATUS`, `SAME_ACCOUNT`, and `BALANCE_LIMIT`.
- Failure records are associated with their original transaction through `transaction_record_id`.
- This table complements, rather than replaces, transaction audit records.
- Failure-record persistence for deposit and withdrawal rejection paths is not yet implemented.

### 2.7 SECURITY_EVENTS

Stores basic security-related events.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| event_id | BIGINT | Primary Key, Identity |
| user_id | BIGINT | Foreign Key, Nullable |
| event_type | VARCHAR(30) | NOT NULL |
| outcome | VARCHAR(20) | NOT NULL |
| ip_address | VARCHAR(45) | Nullable |
| description | VARCHAR(255) | Nullable |
| created_at | TIMESTAMPTZ | NOT NULL |

**Enums:**
- event_type: LOGIN, LOGOUT, UNAUTHORIZED_ACCESS
- outcome: SUCCESS, FAILURE

**Note:**
- `user_id` is nullable because an unauthenticated user may generate a security event.
- Never store passwords, password hashes, authentication tokens, or other credentials in security-event records.
- This table is intended for basic security-event tracking, not advanced security monitoring.

### 2.8 IDEMPOTENCY_RECORDS

Stores idempotency information associated with transaction requests to prevent duplicate financial processing.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| idempotency_key | VARCHAR(100) | Primary Key |
| request_hash | VARCHAR(64) | NOT NULL |
| transaction_id | BIGINT | Foreign Key, UNIQUE, NOT NULL |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**Note:**
- `idempotency_key` is supplied by the client and uniquely identifies a logical transaction request.
- The same key must be reused when retrying the same logical request.
- A new logical transaction request must use a new idempotency key.
- `request_hash` stores the SHA-256 hash of the normalized transaction request payload.
- The request hash includes transaction type, relevant account identifiers, and normalized transaction amount.
- `transaction_id` references `transactions.id`, not `transactions.transaction_id`.
- A repeated key with the same request hash returns the original transaction result without reprocessing.
- Reusing an existing key with a different request hash must be rejected.
- Business-rejected transactions must also have associated idempotency records.
- Idempotency records must be persisted atomically with their associated transactions.
- The foreign key uses `ON DELETE RESTRICT`.

### 2.9 SIMULATION_RUNS

Stores execution metadata and aggregate performance results for transaction-simulator runs.

| Column | PostgreSQL Type | Constraints |
|---|---|---|
| run_id | VARCHAR(36) | Primary Key |
| status | VARCHAR(20) | NOT NULL, CHECK IN (QUEUED, RUNNING, COMPLETED, FAILED) |
| requested_transactions | INTEGER | NOT NULL, CHECK > 0 |
| started_at | TIMESTAMPTZ | Nullable |
| completed_at | TIMESTAMPTZ | Nullable |
| error_message | VARCHAR(2000) | Nullable |
| total_transactions | BIGINT | Nullable |
| successful_transactions | BIGINT | Nullable |
| business_rejected_transactions | BIGINT | Nullable |
| processing_failed_transactions | BIGINT | Nullable |
| executor_rejected_transactions | BIGINT | Nullable |
| exceptional_transactions | BIGINT | Nullable |
| total_duration_millis | BIGINT | Nullable, CHECK >= 0 |
| transactions_per_second | DOUBLE PRECISION | Nullable |
| average_latency_millis | DOUBLE PRECISION | Nullable |
| minimum_latency_millis | DOUBLE PRECISION | Nullable |
| maximum_latency_millis | DOUBLE PRECISION | Nullable |
| p95_latency_millis | DOUBLE PRECISION | Nullable |
| p99_latency_millis | DOUBLE PRECISION | Nullable |
| created_at | TIMESTAMPTZ | NOT NULL, DEFAULT CURRENT_TIMESTAMP |

**Note:**
- Each record represents one simulator run and stores its lifecycle status and aggregate results.
- Simulator run records are operational metadata; they do not represent individual banking transactions.
- The table has no foreign key to `transactions`.
- Completed and failed runs are eligible for retention cleanup according to the configured retention period.

---

## 3. Relationships

| Parent Table | Child Table | Relationship |
|---|---|---|
| USERS | CUSTOMERS | One-to-zero-or-one |
| CUSTOMERS | ACCOUNTS | One-to-many |
| ACCOUNTS | TRANSACTIONS | One-to-many through source account |
| ACCOUNTS | TRANSACTIONS | One-to-many through destination account |
| TRANSACTIONS | TRANSACTION_AUDIT | One-to-many |
| TRANSACTIONS | FAILED_TRANSACTIONS | One-to-zero-or-one |
| USERS | SECURITY_EVENTS | One-to-many |
| TRANSACTIONS | IDEMPOTENCY_RECORDS | One-to-zero-or-one |

`SIMULATION_RUNS` is independent operational metadata and has no foreign-key relationship with the financial transaction tables.

---

## 4. Database Integrity Rules

The database enforces the following rules:

1. Every table must have a primary key.
2. User email, customer phone number, account number, transaction identifier, and idempotency key must be unique.
3. Foreign keys must maintain referential integrity.
4. Account balances cannot be negative.
5. Transaction amounts must be greater than zero.
6. Transaction-specific source and destination account rules must be enforced.
7. Same-account transfers are permitted only when their transaction status is `REJECTED`.
8. Reusing an idempotency key with the same request hash must not create another financial transaction.
9. Reusing an idempotency key with a different request hash must be rejected.
10. Each idempotency record must reference an existing transaction.
11. A transaction can have at most one associated idempotency record.
12. A transaction can have at most one associated failure record.
13. Historical financial records must not be accidentally deleted.

### Constraint Naming Convention

Database constraints follow standardized naming prefixes:

| Prefix | Constraint Type | Example |
|---|---|---|
| `pk_` | Primary Key | `pk_accounts` |
| `fk_` | Foreign Key | `fk_transactions_source_account` |
| `uq_` | Unique | `uq_accounts_account_number` |
| `ck_` | Check | `ck_transactions_account_structure` |
| `nn_` | Not Null | `nn_accounts_balance` |

### Referential deletion policy

- Financial records should use RESTRICT or NO ACTION where deletion could destroy transaction history.
- Users should generally be deactivated rather than deleted.
- Security-event user references may use SET NULL if user deletion is explicitly supported.

---

## 5. Indexing Strategy

The following indexes are planned to support frequently executed queries.

| Table | Column(s) | Purpose |
|---|---|---|
| accounts | customer_id | Retrieve accounts belonging to a customer |
| transactions | source_account_id, created_at | Retrieve outgoing transactions |
| transactions | destination_account_id, created_at | Retrieve incoming transactions |
| transactions | status, created_at | Filter transactions by status and date |
| transaction_audit | transaction_record_id, created_at | Retrieve transaction audit history |
| security_events | user_id, created_at | Retrieve security events for a user |
| idempotency_records | idempotency_key | Retrieve existing transaction results and detect duplicate requests |
| simulation_runs | status | Find queued, running, completed, and failed simulator runs |
| simulation_runs | completed_at | Identify completed or failed runs eligible for retention cleanup |

---

## 6. Data Type Decisions

| Requirement | PostgreSQL | Java |
|---|---|---|
| Monetary values | NUMERIC(19,2) | BigDecimal |
| Primary keys | BIGINT IDENTITY | Long |
| Timestamps | TIMESTAMPTZ | Instant |
| Text | VARCHAR | String |
| Boolean values | BOOLEAN | Boolean / boolean |

**Note:**

Floating-point types such as REAL and DOUBLE PRECISION must not be used for financial balances or transaction amounts.

---

## 7. Transaction Processing and Consistency

Financial operations execute within database transactions using Spring's declarative transaction management.

### Transfer Processing Flow

1. Receive the transfer request.
2. Validate the transaction amount.
3. Retrieve source and destination accounts.
4. Validate account existence and account status.
5. Reject transfers involving the same account.
6. Validate source account balance.
7. Validate destination account balance limits.
8. Create and persist the transaction record.
9. Update source and destination account balances.
10. Record transaction audit information.
11. Commit the database transaction.

### Transfer Rejection Flow

When a transfer fails business validation:

1. Mark the transaction as `REJECTED`.
2. Persist the rejected transaction record.
3. Create the associated `FailedTransaction` record.
4. Record the failure category, reason, and processing stage.
5. Persist the transaction audit record.
6. Commit the rejected transaction and its failure information without modifying account balances.

All these database operations participate in the same transaction boundary.

If an unexpected persistence failure occurs, the entire database transaction must roll back, including account balance changes, transaction records, failure records, and audit records.

### Idempotency Processing Flow

1. Receive the transaction request with its idempotency key.
2. Normalize the request payload and calculate its SHA-256 hash.
3. Check whether an idempotency record already exists for the key.
4. If the key exists and the request hash matches, return the original transaction result.
5. If the key exists but the request hash differs, reject the request.
6. If the key does not exist, proceed with transaction processing.
7. Persist the transaction and its idempotency record atomically.
8. Update account balances when applicable.
9. Persist applicable audit and failure records.
10. Commit the database transaction.

### Concurrent Idempotency Requests

- The primary key on `idempotency_records.idempotency_key` prevents duplicate key records.
- Concurrent requests using the same key must not independently execute the financial operation.
- A competing duplicate-key insertion must cause its transaction to roll back.
- After rollback, retrieve the committed idempotency record.
- Matching request hashes return the original transaction result.
- Different request hashes must be rejected.
- Unexpected failures must roll back the transaction, idempotency record, balance changes, and associated audit or failure records.

## 8. Concurrency Control

The project uses database-level concurrency control to prevent simultaneous operations from corrupting account balances.

- The Account entity uses JPA's `@Version` annotation for optimistic locking.
- Conflicting concurrent updates are detected through version checks.
- Transfers update source and destination accounts within one database transaction.
- Account balance consistency is maintained through atomic transaction processing.
- Rejected transfers do not modify account balances.
- Unexpected processing failures trigger transaction rollback.
  -Optimistic locking is retained as the account concurrency-control strategy.
- Idempotency keys prevent duplicate execution of the same logical transaction request.
- Database uniqueness constraints protect against concurrent duplicate idempotency keys.
- Optimistic locking protects account balances from conflicting concurrent updates.
- Idempotency and optimistic locking address different concurrency problems and are used together.
---