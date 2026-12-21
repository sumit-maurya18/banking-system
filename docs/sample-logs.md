# Sample Application Logs

## Overview

This document contains representative log entries captured during Day 12 logging and exception-handling verification.

The entries demonstrate:
- Executor rejection.
- Transaction execution failure.
- Successful deposit, withdrawal, and transfer.
- Global exception handling.
- Structured logging with MDC context.

## 1. Executor Rejection

```text
2026-12-21 10:00:49.753 WARN [main] [simulationId=N/A] [transactionId=N/A] [operation=DEPOSIT] [outcome=REJECTED] [accountRef=1] [durationMs=N/A] [errorCategory=EXECUTOR_REJECTED] c.b.b.s.TransactionProcessingService - Transaction submission rejected by executor. operation=DEPOSIT, accountRef=1, errorCategory=RejectedExecutionException
```

## 2. Transaction Execution Failure

```text
2026-12-21 10:00:49.905 ERROR [pool-4-thread-1] [simulationId=N/A] [transactionId=N/A] [operation=DEPOSIT] [outcome=FAILED] [accountRef=1] [durationMs=5] [errorCategory=IllegalStateException] c.b.b.s.TransactionProcessingService - Transaction execution failed. operation=DEPOSIT, durationMs=5, errorCategory=IllegalStateException
```

## 3. Successful Transfer

```text
2026-12-21 10:00:49.946 INFO [pool-5-thread-1] [simulationId=N/A] [transactionId=N/A] [operation=TRANSFER] [outcome=SUCCESS] [accountRef=source=1,destination=2] [durationMs=1] [errorCategory=N/A] c.b.b.s.TransactionProcessingService - Transaction completed successfully. operation=TRANSFER, outcome=SUCCESS, durationMs=1
```

## 4. Successful Withdrawal

```text
2026-12-21 10:00:49.962 INFO [pool-6-thread-1] [simulationId=N/A] [transactionId=N/A] [operation=WITHDRAWAL] [outcome=SUCCESS] [accountRef=1] [durationMs=0] [errorCategory=N/A] c.b.b.s.TransactionProcessingService - Transaction completed successfully. operation=WITHDRAWAL, outcome=SUCCESS, durationMs=0
```

## 5. Successful Deposit

```text
2026-12-21 10:00:49.971 INFO [pool-7-thread-1] [simulationId=N/A] [transactionId=N/A] [operation=DEPOSIT] [outcome=SUCCESS] [accountRef=1] [durationMs=0] [errorCategory=N/A] c.b.b.s.TransactionProcessingService - Transaction completed successfully. operation=DEPOSIT, outcome=SUCCESS, durationMs=0
```

## 6. Global Exception Handler

### Account Not Found

```text
2026-12-21 10:12:46.048 WARN [main] ... [errorCategory=ACCOUNT_NOT_FOUND] c.b.b.e.GlobalExceptionHandler - Request failed | category=ACCOUNT_NOT_FOUND | status=404 | method= | path=/api/test | exceptionType=AccountNotFoundException
```

### Database Constraint Violation

```text
2026-12-21 10:12:46.063 WARN [main] ... [errorCategory=DATABASE_CONSTRAINT_VIOLATION] ... status=409 ... DataIntegrityViolationException
```

### Optimistic Lock Conflict

```text
2026-12-21 10:12:46.066 WARN [main] ... [errorCategory=OPTIMISTIC_LOCK_CONFLICT] ... status=409 ... OptimisticLockException
```

### Unexpected Exception

```text
2026-12-21 10:12:46.072 ERROR [main] ... [outcome=FAILED] [errorCategory=UNEXPECTED_ERROR] c.b.b.e.GlobalExceptionHandler - Unexpected error occurred | method= | path=/api/test | exceptionType=RuntimeException
```

### Invalid Transaction Amount

```text
2026-12-21 10:15:22.107 WARN [main] ... [errorCategory=INVALID_TRANSACTION_AMOUNT] ... status=400 ... InvalidTransactionAmountException
```

## 7. Log Field Reference

| Field | Purpose |
|---|---|
| Timestamp | Time when the event was logged |
| Level | INFO, WARN, or ERROR |
| Thread | Thread that processed the operation |
| simulationId | Simulation execution identifier |
| transactionId | Transaction identifier |
| operation | Deposit, withdrawal, or transfer |
| outcome | SUCCESS, REJECTED, or FAILED |
| accountRef | Relevant account reference |
| durationMs | Processing duration in milliseconds |
| errorCategory | Classification of the error |
| Logger | Class that generated the log |

## 8. Notes

- These are captured test log entries, not manually generated examples.
- `N/A` values are preserved where the captured test output did not contain the corresponding MDC value.
- The abbreviated `...` portions are retained exactly where the captured output was abbreviated.
- Runtime log files are excluded from Git. This document preserves representative log evidence for project review.