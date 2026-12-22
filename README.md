# Multi-Threaded Banking Transaction Processing System

A Java-based banking application designed to process financial transactions safely and efficiently under concurrent workloads.

The system focuses on transaction consistency, concurrency control, secure account management, transaction auditing, and reliable failure handling.

## 1. Project Overview

The Multi-Threaded Banking Transaction Processing System simulates core banking operations while maintaining data integrity during simultaneous transaction requests.

The application is designed to support customer management, bank account management, deposits, withdrawals, and fund transfers.

A bounded thread pool processes multiple transactions concurrently. Database transactions, idempotency coordination, and optimistic locking protect account balances from race conditions and inconsistent updates.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java 25 |
| Framework | Spring Boot 4.2.0 |
| Build Tool | Maven |
| Packaging | Jar |
| Backend | Spring MVC |
| Database | PostgreSQL 18 |
| ORM | Spring Data JPA, Hibernate |
| Frontend | Thymeleaf, Bootstrap 5 |
| Security | Spring Security, BCrypt |
| Validation | Jakarta Bean Validation |
| Logging | SLF4J, Logback |
| Concurrency | ExecutorService, ThreadPoolExecutor |
| Testing | JUnit 5, Mockito, AssertJ |
| Monitoring | Spring Boot Actuator |
| Version Control | Git, GitHub |

## 3. Core Features

System capabilities:

- Customer registration and management.
- Bank account creation and management.
- Deposit and withdrawal operations.
- Fund transfers between accounts.
- Account balance and transaction history.
- Concurrent transaction processing.
- Thread-safe balance updates.
- Transaction identification and duplicate request prevention.
- Transaction auditing and failure tracking.
- Secure authentication and authorization.
- Transaction reporting and performance analysis.

## 4. Project Structure

```text
banking-system/
â”‚
â”œâ”€â”€ .git/
â”œâ”€â”€ .idea/
â”œâ”€â”€ .mvn/
â”œâ”€â”€ database/
â”œâ”€â”€ docs/
â”‚   â”œâ”€â”€ database-design.md
â”‚   â””â”€â”€ erd.md
â”‚
â”œâ”€â”€ src/
â”‚   â”œâ”€â”€ main/
â”‚   â”‚   â”œâ”€â”€ java/
â”‚   â”‚   â”‚   â””â”€â”€ com/
â”‚   â”‚   â”‚       â””â”€â”€ banking/
â”‚   â”‚   â”‚           â””â”€â”€ bankingSystem/
â”‚   â”‚   â”‚               â”œâ”€â”€ BankingSystemApplication.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ config/
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ SimulatorExecutorConfig.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ SimulatorProperties.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ TransactionExecutorConfig.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ controller/
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ SimulationAdminController.java
â”‚   â”‚   â”‚               â”œâ”€â”€ dto/
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ entity/
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ Account.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ Customer.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ FailedTransaction.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ SecurityEvent.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ SimulationRun.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ Transaction.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ TransactionAudit.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ User.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ enums/
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountStatus.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountType.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ SecurityEventOutcome.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ TransactionStatus.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ TransactionType.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ UserRole.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ UserStatus.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ exceptions/
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountNotActiveException.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountNotFoundException.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountOwnershipException.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ GlobalExceptionHandler.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ InvalidTransactionAmountException.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â”œâ”€â”€ repository/
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ AccountRepository.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ CustomerRepository.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ FailedTransactionRepository.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ SecurityEventRepository.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ SimulationRunRepository.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ TransactionAuditRepository.java
â”‚   â”‚   â”‚               â”‚   â”œâ”€â”€ TransactionRepository.java
â”‚   â”‚   â”‚               â”‚   â””â”€â”€ UserRepository.java
â”‚   â”‚   â”‚               â”‚
â”‚   â”‚   â”‚               â””â”€â”€ service/
â”‚   â”‚   â”‚                   â”œâ”€â”€ AccountService.java
â”‚   â”‚   â”‚                   â”œâ”€â”€ TransactionAuditService.java
â”‚   â”‚   â”‚                   â”œâ”€â”€ TransactionProcessingService.java
â”‚   â”‚   â”‚                   â”œâ”€â”€ TransactionService.java
â”‚   â”‚   â”‚                   â”‚
â”‚   â”‚   â”‚                   â””â”€â”€ implementation/
â”‚   â”‚   â”‚                       â”œâ”€â”€ AccountServiceImplementation.java
â”‚   â”‚   â”‚                       â”œâ”€â”€ TransactionAuditServiceImplementation.java
â”‚   â”‚   â”‚                       â””â”€â”€ TransactionServiceImplementation.java
â”‚   â”‚   â”‚
â”‚   â”‚   â””â”€â”€ resources/
â”‚   â”‚       â”œâ”€â”€ static/
â”‚   â”‚       â”œâ”€â”€ templates/
â”‚   â”‚       â”œâ”€â”€ application.properties
â”‚   â”‚       â””â”€â”€ schema.sql
â”‚   â”‚
â”‚   â””â”€â”€ test/
â”‚       â””â”€â”€ java/
â”‚           â””â”€â”€ com/
â”‚               â””â”€â”€ banking/
â”‚                   â””â”€â”€ bankingSystem/
â”‚                       â”œâ”€â”€ BankingSystemApplicationTests.java
â”‚                       â”‚
â”‚                       â”œâ”€â”€ config/
â”‚                       â”‚   â””â”€â”€ TransactionExecutorConfigTest.java
â”‚                       â”‚
â”‚                       â”œâ”€â”€ entity/
â”‚                       â”‚   â”œâ”€â”€ EntityPersistenceTest.java
â”‚                       â”‚   â””â”€â”€ EntityValidationTest.java
â”‚                       â”‚
â”‚                       â”œâ”€â”€ exceptions/
â”‚                       â”‚   â””â”€â”€ GlobalExceptionHandlerTest.java
â”‚                       â”‚
â”‚                       â”œâ”€â”€ repository/
â”‚                       â”‚   â”œâ”€â”€ AccountRepositoryTest.java
â”‚                       â”‚   â”œâ”€â”€ CustomerRepositoryTest.java
â”‚                       â”‚   â”œâ”€â”€ FailedTransactionRepositoryTest.java
â”‚                       â”‚   â”œâ”€â”€ SecurityEventRepositoryTest.java
â”‚                       â”‚   â”œâ”€â”€ TransactionAuditRepositoryTest.java
â”‚                       â”‚   â”œâ”€â”€ TransactionRepositoryTest.java
â”‚                       â”‚   â””â”€â”€ UserRepositoryTest.java
â”‚                       â”‚
â”‚                       â””â”€â”€ service/
â”‚                           â”œâ”€â”€ AccountConcurrencyIntegrationTest.java
â”‚                           â”œâ”€â”€ TransactionProcessingConcurrencyIntegrationTest.java
â”‚                           â”œâ”€â”€ TransactionProcessingServiceTest.java
â”‚                           â”œâ”€â”€ TransactionRollbackIntegrationTest.java
â”‚                           â”‚
â”‚                           â””â”€â”€ implementation/
â”‚                               â”œâ”€â”€ AccountServiceImplementationTest.java
â”‚                               â”œâ”€â”€ TransactionAuditServiceImplementationTest.java
â”‚                               â”œâ”€â”€ TransactionServiceImplementationTest.java
â”‚                               â””â”€â”€ TransactionServiceIntegrationTest.java
â”‚
â”œâ”€â”€ target/                  # Generated Maven build output
â”œâ”€â”€ .env
â”œâ”€â”€ .gitattributes
â”œâ”€â”€ .gitignore
â”œâ”€â”€ banking-system.iml
â”œâ”€â”€ classpath.txt
â”œâ”€â”€ HELP.md
â”œâ”€â”€ mvnw
â”œâ”€â”€ mvnw.cmd
â”œâ”€â”€ pom.xml
â””â”€â”€ README.md
```

## 5. Prerequisites

Install the following software before running the application:

- JDK 25
- PostgreSQL 18
- Git
- IntelliJ IDEA or another Java IDE

Maven can also be executed using the included Maven Wrapper.

Verify the installations:

```powershell
java -version
psql --version
git --version
```

## 6. Database Setup

The application uses PostgreSQL as its relational database.

### Step 1: Create the application user

Log in to PostgreSQL as an administrator and execute:

```sql
CREATE USER banking_app WITH LOGIN PASSWORD 'your_password';
```

### Step 2: Create the database

```sql
CREATE DATABASE banking_system OWNER banking_app;
```

### Step 3: Configure schema ownership

Connect to the database:

```sql
\c banking_system
```

Execute:

```sql
ALTER SCHEMA public OWNER TO banking_app;
```

### Step 4: Configure environment variables

Open PowerShell in the project directory and configure:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/banking_system"
$env:DB_USERNAME="banking_app"
$env:DB_PASSWORD="your_password"
```

Replace `your_password` with the actual password assigned to `banking_app`.

These variables apply to the current PowerShell session.

Never commit actual database credentials to the repository.

## 7. Application Configuration

Database connection properties are maintained in:

```text
src/main/resources/application.properties
```

The application reads database configuration through environment variables.

Hibernate schema generation is disabled (`spring.jpa.hibernate.ddl-auto=validate`). Database schema initialization is not automatic (`spring.sql.init.mode=never`); the checked-in `schema.sql` is used to manage the schema.

The transaction simulator is disabled by default. Its current settings are maintained in `application.properties`:

```properties
banking.simulator.enabled=false
banking.simulator.total-transactions=50000
banking.simulator.max-in-flight=100
banking.simulator.fixture-account-count=100
banking.simulator.initial-balance=100000.00
banking.simulator.retention-days=30
banking.simulator.cleanup-cron=0 0 2 * * *
```

## 8. Database Architecture

The database contains nine tables:

| Table | Responsibility |
|---|---|
| users | Authentication and authorization information |
| customers | Customer profile information |
| accounts | Bank account details and current balances |
| transactions | Primary financial transaction records |
| transaction_audit | Transaction processing history |
| failed_transactions | Structured failure information |
| security_events | Basic security-related events |
| idempotency_records | Idempotency keys, request hashes, and references to original transactions |
| simulation_runs | Simulator run lifecycle, aggregate outcome counts, and performance metrics |

### Entity Relationships

- USERS â†’ CUSTOMERS: One-to-zero-or-one.
- CUSTOMERS â†’ ACCOUNTS: One-to-many.
- ACCOUNTS â†’ TRANSACTIONS: One-to-many through source and destination account references.
- TRANSACTIONS â†’ TRANSACTION_AUDIT: One-to-many.
- TRANSACTIONS â†’ FAILED_TRANSACTIONS: One-to-zero-or-one.
- USERS â†’ SECURITY_EVENTS: One-to-many.
- SIMULATION_RUNS: Independent run-history table; it has no foreign-key relationship to individual banking transactions.

### Database Design Documentation

Detailed database design documents are maintained in the `docs/` directory.

| File | Responsibility |
|---|---|
| docs/erd.md | Entity Relationship Diagram and table relationships |
| docs/database-design.md | Table specifications, data types, constraints, indexes, and database design decisions |

## 9. Important Database Design Decisions

### Monetary Precision

| Layer | Data Type |
|---|---|
| PostgreSQL | NUMERIC(19,2) |
| Java | BigDecimal |

Floating-point types such as REAL and DOUBLE PRECISION must not be used for financial balances or transaction amounts.

### Transaction Identification

The system uses three distinct identifiers:

- `transactions.id` is the internal database primary key.
- `transactions.transaction_id` is the server-generated unique transaction identifier.
- `idempotency_records.idempotency_key` is the client-supplied key identifying a logical transaction request.

The transaction identifier and idempotency key serve different purposes. The idempotency key is used to recognize retries and prevent duplicate financial processing.

### Transaction Auditing

Transaction records and transaction audit records are maintained separately.

- `transactions` stores the primary financial operation.
- `transaction_audit` stores multiple processing events associated with that operation.
- `failed_transactions` stores structured failure information.

Application diagnostic logs are maintained separately using SLF4J and Logback.

### Security Event Outcome

Security event outcomes are represented using the `SecurityEventOutcome` Java enum.

Supported values:

- `SUCCESS`
- `FAILURE`

JPA persists enum values using:

```java
@Enumerated(EnumType.STRING)
```

The PostgreSQL CHECK constraint enforces the same allowed values.

### 9. Concurrency Control

### Concurrency Control

The project uses optimistic locking through JPA's `@Version` annotation.

The `accounts` table contains a `version` column to detect conflicting concurrent updates and prevent lost updates.

Optimistic-locking conflicts are handled through exception propagation, idempotency conflict resolution, and configurable fixed-delay retries. The retry policy supports configurable maximum attempts and retry delay.

Fund transfers execute atomically. Account updates are issued in deterministic ascending account-ID order to reduce deadlock risk during concurrent transfers.

If either account update fails, the entire database transaction must roll back.

Concurrent account updates, withdrawals, deposits, and transfers are covered by integration tests.

Idempotency processing uses a database-enforced primary key on `idempotency_key`. Newly constructed `IdempotencyRecord` entities implement Spring Data JPA's `Persistable<String>` interface so that new records are persisted rather than incorrectly merged.

## 10. Running the Application

Navigate to the project root:

```powershell
cd D:\bankingSystem\banking-system
```

Run the application:

```powershell
mvn spring-boot:run
```

Alternatively, use the Maven Wrapper:

```powershell
.\mvnw.cmd spring-boot:run
```

Once the application starts, access:

```text
http://localhost:8080
```

## 11. Running Tests

Execute the complete test suite:

```powershell
mvn clean test
```

Using Maven Wrapper:

```powershell
.\mvnw.cmd clean test
```

Run an individual test class:

```powershell
mvn test -Dtest=SecurityEventRepositoryTest
```

## 12. Repository Layer

Implemented seven Spring Data JPA repository interfaces under:

```text
src/main/java/com/banking/bankingSystem/repository/
```

### Implemented Repositories

| Repository | Query Capabilities |
|---|---|
| UserRepository | Find users by email and role |
| AccountRepository | Find accounts by account number and customer ID |
| CustomerRepository | Find customers by user ID and phone number |
| TransactionRepository | Find transactions by transaction ID, source account, destination account and status |
| FailedTransactionRepository | Find failed transactions by transaction ID and error category |
| TransactionAuditRepository | Find transaction audit records by transaction ID and chronological order |
| SecurityEventRepository | Find security events by user ID, event type and outcome |

All repository interfaces extend `JpaRepository<Entity, Long>`.

### Query Implementation

The repository layer uses Spring Data JPA derived query methods to retrieve records based on entity properties and relationships.

A custom JPQL query is implemented in `UserRepository` to retrieve users by role.

Example:

```java
@Query("SELECT u FROM User u WHERE u.role = :role")
List<User> findUsersByRole(@Param("role") UserRole role);
```

Nested property navigation is used for queries involving entity relationships, such as customer IDs and account IDs.

### Repository Integration Testing

Repository integration tests use:

- JUnit 5
- Spring Boot `@DataJpaTest`
- Spring Data JPA
- Hibernate
- PostgreSQL
- EntityManager where required

The tests validate repository query behavior against the configured PostgreSQL database.

Test coverage includes:

- Successful record retrieval.
- Queries involving entity relationships.
- Queries involving enum values.
- Empty-result scenarios.
- Custom JPQL query execution.

## 13. Database Scripts

| File | Responsibility | Status |
|---|---|---|
| `src/main/resources/schema.sql` | Database tables, relationships, constraints, and indexes | Completed |
| `database/seed.sql` | Initial and sample database records | Planned |
| `database/reports.sql` | Reporting queries and transaction analysis | Planned |

## 14. Concurrency and Transaction Safety

The system implements concurrent transaction processing using a bounded `ThreadPoolExecutor` and asynchronous execution through `CompletableFuture`.

The transaction simulator uses a separate bounded simulation-runner executor. It submits generated deposit, withdrawal, and transfer requests through the existing `TransactionProcessingService`; it does not implement a separate banking transaction engine. The simulator submission coordinator limits outstanding transaction futures using `banking.simulator.max-in-flight`.

Simulator fixture preparation reuses dedicated simulator accounts without resetting existing balances. Resetting fixture balances is a separate, explicit administrator operation. A process-local guard prevents simulation and fixture reset from overlapping in one application instance; it is not a distributed lock.

Implemented mechanisms:

- Bounded `ThreadPoolExecutor` for controlled concurrent execution.
- Configurable core pool size and maximum pool size.
- Configurable queue capacity and keep-alive time.
- Named worker threads using the `bank-transaction-` prefix.
- `AbortPolicy` for handling executor saturation.
- Asynchronous deposit, withdrawal, and transfer processing through `CompletableFuture`.
- Separate transaction execution through Spring-managed transactional service methods.
- Database transactions for atomic financial operations.
- Optimistic locking through JPA `@Version`.
- Integration tests for concurrent account updates and concurrent withdrawals.

The executor configuration is maintained in:

```text
src/main/java/com/banking/bankingSystem/config/TransactionExecutorConfig.java
```

The asynchronous transaction-processing service is maintained in:

```text
src/main/java/com/banking/bankingSystem/service/TransactionProcessingService.java
```

The executor properties are configured in `application.properties`:

```properties
banking.transaction.executor.core-pool-size=4
banking.transaction.executor.max-pool-size=8
banking.transaction.executor.queue-capacity=100
banking.transaction.executor.keep-alive-seconds=60
```

The system must prevent invalid balances and ensure that concurrent withdrawals cannot collectively withdraw more money than an account holds.

## 15. Logging and Auditing

The application uses SLF4J with Logback for application-level diagnostic logging. Logging is maintained separately from financial transaction records, transaction audit records, failed transaction records, and security events.

### Logging Configuration

Logging is configured through:

```text
src/main/resources/logback-spring.xml
```

The configuration provides:

- Console logging for runtime monitoring.
- Rolling file logging for persistent application diagnostics.
- Time-based and size-based log rotation.
- Configurable log levels, with INFO as the root logging level.

The primary application log is written to:

```text
logs/banking-system.log
```

Archived log files are maintained under:

```text
logs/archive/
```

Generated log files are excluded from version control.

### Structured Transaction Logging

Transaction processing logs capture relevant execution metadata:

- Timestamp
- Log level
- Worker thread name
- Simulation ID
- Transaction ID
- Operation type
- Transaction outcome
- Account reference
- Execution duration
- Error category

The logging system uses SLF4J MDC (Mapped Diagnostic Context) to associate transaction metadata with log events.

### Asynchronous Context Propagation

Because transactions execute through a bounded `ThreadPoolExecutor`, MDC context is explicitly captured from the submitting thread and propagated to the worker thread.

Worker-thread context is restored and cleared after execution to prevent metadata from leaking between unrelated transactions.

Simulation execution uses a unique simulation ID to correlate transaction log entries belonging to the same simulation run.

### Transaction Outcomes and Error Levels

| Event | Log Level |
|---|---|
| Successful transaction | INFO |
| Business-rejected transaction | WARN |
| Executor submission rejection | WARN |
| Unexpected processing failure | ERROR |
| Missing or invalid transaction result | ERROR |

Executor-rejected submissions record a duration of zero because execution never started.

### Exception Handling

`GlobalExceptionHandler.java` centralizes REST exception handling.

Expected business and request-validation failures are logged with categorized error metadata. Unexpected exceptions are logged at ERROR level with their stack traces.

The handler restores previous MDC values after processing each exception.

### Logging Security

Sensitive information must never be written to application logs.

This includes:

- Passwords and password hashes
- Authentication tokens
- Raw idempotency keys
- Sensitive account information

### Sample Logs

Representative transaction log entries and their explanations are documented in:

```text
docs/sample-logs.md
```

Application logs are diagnostic records. Permanent financial and audit history remains stored in PostgreSQL.

## 16. Performance Testing

The configurable transaction simulator supports a workload of up to 50,000 transaction requests, covering deposits, withdrawals, and account-to-account transfers. Workload generation and fixture preparation occur before the benchmark timer starts.

Required transaction-executor worker configurations:

- 1 worker thread
- 5 worker threads
- 10 worker threads
- 20 worker threads

For comparable runs, set the transaction executor's core and maximum pool sizes to the same worker count. Keep queue capacity, `max-in-flight`, database settings, fixture count, initial balance, and workload size identical. Restart the application between configurations.

The simulator records:

- Total transaction requests.
- Successful transactions.
- Business-rejected transactions.
- Processing-failed transactions.
- Executor-rejected transactions.
- Exceptional transactions.
- Total execution time and transactions per second (TPS).
- Average, minimum, maximum, p95, and p99 transaction latency.

The generated workload uses random account selection and amounts, so separate runs are not deterministic replays. Day 11 benchmarking has been completed for 1, 5, 10, and 20 worker configurations. Results and analysis are documented in docs/performance-benchmark.md.

For measurement runs, disable SQL statement logging and SQL formatting, and use identical settings for all worker configurations. Reset only dedicated simulator fixture balances between comparable runs; do not reset ordinary customer balances.


### Completed Work

#### Day 1 : Project Initialization and Environment Setup

- Spring Boot project initialization.
- Maven project configuration.
- PostgreSQL database setup and connectivity.
- Git repository initialization and GitHub integration.
- Project package structure established.

#### Day 2 : Database Design and Entity Implementation

- Database architecture finalized with seven tables.
- Entity Relationship Diagram documentation created.
- Database design specification created.
- PostgreSQL schema created and executed.
- Seven JPA entity classes implemented.
- Entity relationships and enum mappings implemented.
- Optimistic locking configured through JPA `@Version`.

#### Day 3 : Repository Layer and Integration Testing

- Seven Spring Data JPA repository interfaces implemented.
- Derived query methods implemented across all repositories.
- Custom JPQL query implemented in UserRepository.
- SecurityEventOutcome enum introduced with `SUCCESS` and `FAILURE`.
- SecurityEvent entity updated to use `@Enumerated(EnumType.STRING)`.
- SecurityEventRepository updated to use the enum type.
- Entity persistence implementation updated after enum refactoring.

#### Day 4 : Service Layer and Transaction Processing

**Service Implementation**

- AccountService implemented for account retrieval and validation.
- TransactionService implemented with deposit and withdrawal operations.
- Constructor-based dependency injection used.
- Spring declarative transaction management implemented using `@Transactional`.

**Deposit Processing**

- Transaction amount validation.
- Account retrieval and account status validation.
- Pending transaction creation.
- Account balance update using `BigDecimal`.
- Successful or rejected transaction status handling.
- Transaction persistence and audit recording.

**Withdrawal Processing**

- Transaction amount validation.
- Account retrieval and account status validation.
- Pending transaction creation.
- Sufficient balance verification.
- Balance deduction for valid withdrawals.
- Rejection when account is inactive or balance is insufficient.
- Transaction persistence and audit recording.

**Validation and Transaction Safety**

- Null transaction amounts rejected.
- Zero and negative transaction amounts rejected.
- Amounts with more than two decimal places rejected.
- Maximum transaction amount restricted to `99999999999999999.99`.
- Maximum amount aligned with database monetary precision `NUMERIC(19,2)`.
- Invalid amounts rejected before account retrieval and transaction processing.
- Transaction identifiers generated using UUID.
- Transaction completion timestamps maintained using `Instant`.
- Processing duration measured using `System.nanoTime()`.

**Transaction Auditing**

- TransactionAuditService integrated with transaction processing.
- Successful operations generate completion audit records.
- Rejected operations generate rejection audit records.
- Audit recording participates in the existing database transaction.

#### Day 5 : Exception Handling and Validation Improvements

**Exception Handling**

- Introduced `InvalidTransactionAmountException`.
- Updated transaction amount validation to use the custom exception.
- Preserved compatibility by extending `IllegalArgumentException`.
- Retained entity-level invariant protection in `Account.setBalance()`.

**Entity Validation**

- Added Jakarta Bean Validation constraints to Account.
- Added Jakarta Bean Validation constraints to Customer.
- Validated account numbers, customer relationships, account types, account status, and balances.
- Validated customer names, phone numbers, and user relationships.
- Enforced monetary precision using `@Digits(integer = 17, fraction = 2)`.

#### Day 6 : Account-to-Account Fund Transfer and Transaction Safety

**Fund Transfer Processing**

- Implemented account-to-account transfer functionality.
- Added source and destination account retrieval and validation.
- Added account status validation for both accounts.
- Rejected transfers between the same account.
- Validated transaction amounts and source account balance.
- Added destination account balance-limit validation.
- Updated source and destination balances atomically.
- Recorded successful transfer transactions and audit events.

**Transfer Failure Handling**

- Implemented persistence of rejected transfer transactions.
- Integrated `FailedTransactionRepository` into transfer rejection handling.
- Recorded failure category, failure reason, and failure stage.
- Handled insufficient balance, inactive accounts, same-account transfers, and destination balance-limit violations.
- Ensured rejected transfers do not change account balances.
- Maintained atomicity between transaction records, failed-transaction records, and audit records.

**Concurrency and Transaction Consistency**

- Retained optimistic locking using JPA `@Version`.
- Added concurrency handling for conflicting account updates.
- Verified that concurrent updates cannot silently overwrite one another.
- Preserved transaction rollback behavior when audit processing fails.

**Database Improvements**

- Updated the transaction account-structure CHECK constraint.
- Allowed rejected same-account transfers to be persisted.
- Standardized database constraint naming.
- Updated `schema.sql` to reflect the revised database constraints.

#### Day 7: Concurrent Transaction Processing

**Thread Pool Configuration**
- Created `TransactionExecutorConfig.java`.
- Configured a bounded `ThreadPoolExecutor`.
- Added configurable core pool size, maximum pool size, queue capacity, and keep-alive time.
- Configured named worker threads using the `bank-transaction-` prefix.
- Implemented `AbortPolicy` for handling executor overload.

**Asynchronous Transaction Processing**
- Created `TransactionProcessingService.java`.
- Implemented asynchronous methods for deposits, withdrawals, and account-to-account transfers.
- Used `CompletableFuture` for asynchronous execution.
- Handled task-submission failures caused by executor rejection.

**Transaction and Concurrency Safety**
- Retained the existing transactional service methods.
- Preserved optimistic locking through JPA `@Version`.
- Used the configured executor for concurrent transaction processing.
---

#### Day 8: Idempotency and Duplicate Transaction Prevention

**Database Design**
- Introduced the `idempotency_records` table.
- Added `IdempotencyRecord.java` and `IdempotencyRecordRepository.java`.
- Stored the client-supplied idempotency key, SHA-256 request hash, and associated transaction ID.
- Enforced idempotency key uniqueness through the database primary key.
- Updated `docs/database-design.md` and `docs/erd.md`.

**Idempotency Processing**
- Created `IdempotencyCoordinator.java` to coordinate idempotent requests.
- Created `IdempotencyKeyValidator.java` to validate incoming keys.
- Created `RequestHashService.java` to generate deterministic request hashes.
- Created `IdempotentTransactionProcessor.java` to process transactions within a transactional boundary.
- Integrated idempotency coordination with asynchronous transaction processing.

**Duplicate Request Handling**
- Returned the original transaction result when the same key and payload were submitted again.
- Rejected reuse of an existing key with a different request payload.
- Used database uniqueness constraints to handle concurrent requests with the same key.
- Ensured transaction processing and idempotency record persistence occur atomically.
- Preserved idempotency for rejected business transactions.

**Exception Handling and Validation**
- Created `IdempotencyKeyReuseException.java`.
- Created `InvalidIdempotencyKeyException.java`.
- Updated `GlobalExceptionHandler.java` to handle idempotency-related exceptions.
- Added validation for null, blank, oversized, and whitespace-padded idempotency keys.

#### Day 9: Optimistic Locking and Concurrency Control

**Optimistic Locking Verification**

- Verified account version management using JPA `@Version`.
- Added integration testing for concurrent account updates.
- Verified that conflicting updates do not silently overwrite committed balances.
- Verified account version increments after successful updates.

**Optimistic-Locking Conflict Handling**

- Added handling for optimistic-locking failures in idempotency coordination.
- Added tests for conflicts with and without an existing committed idempotency record.
- Preserved the existing optimistic-locking architecture without introducing pessimistic locking.

**Concurrent Transaction Processing**

- Tested concurrent withdrawals against a shared account balance.
- Verified that concurrent withdrawals cannot collectively withdraw more than the available balance.
- Tested concurrent deposits and account balance consistency.
- Tested concurrent transfers in the same and opposite directions.
- Implemented deterministic account update ordering using ascending account IDs to reduce transfer deadlocks.
- Preserved transactional rollback and audit consistency.

**Idempotency Concurrency Improvements**

- Updated `IdempotencyRecord` to implement Spring Data JPA's `Persistable<String>`.
- Added explicit entity-newness detection to ensure newly constructed idempotency records use persistence rather than merge semantics.
- Retained the database primary-key constraint on `idempotency_key`.
- Verified concurrent requests using the same key and identical payload.
- Verified rejection of concurrent requests reusing the same key with different payloads.

#### Day 10: Transaction Simulator and Workload Generation

**Simulator Configuration and Lifecycle**
- Added configurable simulator settings; the simulator is disabled by default.
- Added a separate bounded executor for simulation-runner tasks.
- Added administrator endpoints to queue a run, retrieve its status, and explicitly reset simulator fixtures.
- Added persisted simulation-run lifecycle states: `QUEUED`, `RUNNING`, `COMPLETED`, and `FAILED`.
- Added startup recovery for interrupted runs and retention cleanup for completed/failed run records.

**Fixture and Workload Generation**
- Added dedicated simulator customers and accounts.
- Fixture preparation reuses existing fixtures without resetting balances.
- Added explicit fixture reset with validation before balance mutation.
- Added deposit, withdrawal, and transfer workload generation with unique simulator idempotency keys.
- Added bounded in-flight transaction submission.

**Processing and Reporting**
- Routes generated requests through the existing `TransactionProcessingService`.
- Preserves the existing idempotency, validation, transaction persistence, audit, and optimistic-locking path.
- Classifies successful, business-rejected, processing-failed, executor-rejected, and exceptional outcomes.
- Reports duration, TPS, average latency, minimum/maximum latency, p95, and p99.


#### Day 11: Performance Benchmarking and Retry Policy

**Optimistic-Locking Retry Policy**
- Implemented configurable fixed-delay retries for optimistic-locking failures in `IdempotencyCoordinator`.
- Configured a maximum of 3 attempts.
- Configured the application default retry delay to 25 ms.
- Preserved the existing transaction boundary so each retry executes through a separate transactional processor invocation.
- Preserved optimistic locking using JPA `@Version`.
- Retained idempotency conflict resolution for concurrent requests.

**Performance Benchmarking**
- Executed transaction simulator benchmarks using 50,000 transaction requests per worker configuration.
- Compared executor configurations using 1, 5, 10, and 20 workers.
- Kept queue capacity at 100 and maximum in-flight requests at 100.
- Measured execution duration, throughput, average latency, p95 latency, p99 latency, and transaction outcome distribution.
- Recorded benchmark results and analysis in `docs/performance-benchmark.md`.

**Retry Policy Evaluation**
- Evaluated an exponential-backoff retry experiment.
- Compared its measured performance against the fixed-delay baseline.
- Retained fixed-delay retries based on the observed benchmark results.
- Deferred further retry-policy optimization until the complete application is running.

#### Day 12: Structured Logging and Exception Handling

**Logging Infrastructure**
- Configured Logback using `logback-spring.xml`.
- Implemented console logging and rolling file logging.
- Configured application log rotation and retention.
- Established a common application log file for runtime diagnostics.

**Structured Transaction Logging**
- Added structured transaction metadata using SLF4J MDC.
- Included transaction ID, operation, outcome, account reference, worker thread, simulation ID, duration, and error category.
- Implemented MDC context propagation across asynchronous executor threads.
- Added MDC cleanup and restoration to prevent context leakage between worker tasks.
- Added duration metadata for executor-rejected submissions.

**Simulation Correlation**
- Propagated simulation IDs into asynchronous transaction execution.
- Verified that transaction log entries from a simulation run contain the corresponding simulation ID.

**Exception Handling**
- Strengthened centralized exception logging in `GlobalExceptionHandler`.
- Added categorized logging for expected business and validation failures.
- Added ERROR-level logging with stack traces for unexpected exceptions.
- Preserved HTTP response mappings and restored MDC context after exception handling.

**Security Event Repository Improvements**
- Added user-scoped security event repository query methods.
- Updated repository tests to avoid unrelated security-event records affecting user-specific test results.

**Documentation**
- Documented the logging architecture, metadata fields, log levels, and security considerations in README.
- Added representative logging examples in `docs/sample-logs.md`.

## Day 13 — SQL Reporting and Query Analysis

Implemented five administrative reporting capabilities:

1. **Top 10 Accounts by Transaction Volume** — ranks accounts by transaction involvement and total transaction amount.
2. **Failed Transactions by Reason** — groups persisted failed transaction records by error category, reason, and failure stage.
3. **Daily Transaction Volume** — reports successful transaction amounts by date and transaction type.
4. **High-Activity Accounts** — identifies accounts exceeding a configurable transaction-count threshold.
5. **Customer Transaction History** — retrieves paginated transaction history involving a customer's accounts.

### Reporting API Endpoints

| Endpoint | Purpose |
|---|---|
| `GET /api/v1/admin/reports/top-accounts` | Top 10 accounts |
| `GET /api/v1/admin/reports/failed-transactions` | Failed transactions grouped by reason |
| `GET /api/v1/admin/reports/daily-volume?from=&to=` | Daily successful transaction volume |
| `GET /api/v1/admin/reports/high-activity-accounts?threshold=10` | Accounts above transaction threshold |
| `GET /api/v1/admin/reports/customers/{customerId}/transactions?page=0&size=20` | Paginated customer transaction history |

### PostgreSQL Query Analysis

Three reporting queries were analyzed using `EXPLAIN ANALYZE` against the local PostgreSQL database.

| Query | Execution Time | Main Observation |
|---|---:|---|
| Daily successful transaction volume | 607.792 ms | Sequential scan and external merge sort |
| Customer transaction history | 149.067 ms | Customer account index used; parallel transaction scan |
| Top 10 accounts by transaction volume | 1,944.300 ms | Broad transaction scans, aggregation, and disk-based sorting |

## Day 14 — User Interface Development

Developed the administrative and customer-facing web interfaces using
Thymeleaf, Bootstrap 5, and the existing banking application theme.

### Admin Dashboard UI

- Developed the admin dashboard layout and navigation.
- Added the transaction simulator configuration and execution interface.
- Integrated the existing SQL reporting capabilities into the admin dashboard UI.
- Added the customer creation page to the admin interface.

### Customer Dashboard UI

- Developed the customer dashboard.
- Added interfaces for deposits, withdrawals, and account-to-account transfers.
- Added transaction-related forms, tables, alerts, and validation feedback.

### Development Progress

| Day | Focus | Status |
|---|---|---|
| Day 1 | Project Initialization | Completed |
| Day 2 | Database Design and Entities | Completed |
| Day 3 | Repository Layer and Integration Testing | Completed |
| Day 4 | Service Layer and Transaction Processing | Completed |
| Day 5 | Exception Handling and Validation Improvements | Completed |
| Day 6 | Account-to-Account Fund Transfer and Transaction Safety | Completed |
| Day 7 | Concurrent Transaction Processing | Completed |
| Day 8 | Idempotency and Duplicate Transaction Prevention | Completed |
| Day 9 | Optimistic Locking and Concurrency Control | Completed |
| Day 10 | Transaction Simulator and Workload Generation | Completed |
| Day 11 | Performance Benchmarking and Optimistic-Locking Retry Policy | Completed |
| Day 12 | Structured Logging and Exception Handling | Completed |
| Day 13 | SQL Reporting and Query Analysis | Completed |
| Day 14 | Admin and Customer UI Development | Completed |

### Next Phase

**Day 15 — Final Integration, Verification, and Project Completion**