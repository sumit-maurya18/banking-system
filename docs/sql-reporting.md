
# SQL Reporting and Query Performance Analysis

## 1. Overview

The banking system provides five SQL-based reporting capabilities:

1. Top 10 accounts by transaction volume.
2. Failed transactions grouped by category, reason and stage.
3. Daily successful transaction amount grouped by transaction type.
4. Accounts exceeding a configurable transaction threshold.
5. Paginated transaction history for a customer.

Reports are implemented using Spring Data JPA native SQL queries in `TransactionReportingRepository`.

## 2. Reporting Definitions

### 2.1 Top 10 Accounts by Transaction Volume

- Counts transactions involving an account as either source or destination.
- Uses UNION to eliminate duplicate account-transaction pairs.
- Orders accounts by transaction count and total transaction amount.
- Returns a maximum of 10 accounts.
- A transfer contributes to both participating accounts.

### 2.2 Failed Transactions Grouped by Reason

- Reads records from `failed_transactions`.
- Groups records by error category, failure reason and failure stage.
- Displays the number of failures in each group.
- Does not represent every rejected transaction unless a corresponding failure record exists.

### 2.3 Daily Successful Transaction Volume

- Filters transactions with status SUCCESS.
- Uses a configurable time range.
- Groups transactions by date and transaction type.
- Calculates transaction count and total amount.
- Excludes failed, rejected and pending transactions.

### 2.4 High-Activity Accounts

- Accepts a configurable transaction-count threshold.
- Counts source and destination account involvement.
- Returns accounts whose transaction count is strictly greater than the threshold.
- Uses UNION to avoid counting the same account-transaction pair twice.

### 2.5 Customer Transaction History

- Retrieves transactions involving any account owned by the selected customer.
- Includes source and destination account numbers.
- Orders records by transaction creation time, newest first.
- Supports pagination.

## 3. Existing Database Indexes

The following indexes are defined in `schema.sql`:

| Index | Columns | Purpose |
|---|---|---|
| idx_accounts_customer_id | customer_id | Customer account lookup |
| idx_transactions_source_created | source_account_id, created_at | Source-account transaction lookup |
| idx_transactions_destination_created | destination_account_id, created_at | Destination-account transaction lookup |
| idx_transactions_status_created | status, created_at | Transaction status and date filtering |
| idx_transaction_audit_record_created | transaction_record_id, created_at | Transaction audit lookup |
| idx_security_events_user_created | user_id, created_at | Security event lookup |

Primary-key and UNIQUE constraints also create supporting indexes.

## 4. PostgreSQL Query Plan Analysis

Query analysis was performed using:

`EXPLAIN (ANALYZE, BUFFERS)`

The queries were executed against the local PostgreSQL banking_system database.

### 4.1 Daily Successful Transaction Volume

Execution time: **607.792 ms**

Observed execution characteristics:

- Sequential scan on transactions.
- 420,476 rows matched the filter.
- 6,428 rows were removed by the filter.
- External merge sort used approximately 12,488 kB of disk.
- Temporary buffer reads: 1,561.
- Temporary buffer writes: 1,567.
- The existing idx_transactions_status_created index was not selected.

Analysis:

The selected 30-day range included a large proportion of the transaction records. PostgreSQL selected a sequential scan rather than an index scan. The sort operation spilled to temporary disk storage.

### 4.2 Customer Transaction History

Execution time: **149.067 ms**

Observed execution characteristics:

- Parallel sequential scan on transactions.
- Two parallel workers were launched.
- idx_accounts_customer_id was used to retrieve customer accounts.
- Primary-key indexes were used for source and destination account lookups.
- The semi-join repeatedly evaluated the source/destination account condition.
- The final result returned 20 rows.

Analysis:

The customer account lookup uses the existing customer index. However, the transaction table is still scanned in parallel. The OR condition in the EXISTS predicate contributes to repeated join-filter evaluation.

### 4.3 Top 10 Accounts by Transaction Volume

Execution time: **1,944.300 ms**

Observed execution characteristics:

- Two sequential scans on transactions.
- 568,850 rows entered the UNION processing stage.
- Hash aggregation used 9 batches.
- Hash aggregation disk usage was approximately 23,520 kB.
- External merge sort used approximately 40,704 kB of disk.
- The final top-N heapsort returned 10 rows.
- The existing source-account and destination-account indexes were not selected.

Analysis:

This was the most expensive of the three analyzed reports. It processes account involvement across the transaction table and performs duplicate elimination, aggregation, joins and sorting.

## 5. Performance Comparison

| Report | Execution time |
|---|---:|
| Daily successful transaction volume | 607.792 ms |
| Customer transaction history | 149.067 ms |
| Top 10 accounts by transaction volume | 1,944.300 ms |

The top-accounts report had the highest measured execution time.

## 6. Performance Considerations

1. Large transaction scans can become expensive as transaction volume grows.
2. Aggregation and sorting can spill to temporary disk storage.
3. Customer history currently uses a parallel scan of the transaction table.
4. Existing indexes should be evaluated against actual workload and query plans.
5. Index changes should be justified by measured performance improvements.

No additional indexes were introduced solely on the basis of assumptions.

## 7. Conclusion

The five reporting queries are implemented using PostgreSQL native SQL and Spring Data JPA projections.

Three representative queries were analyzed using EXPLAIN ANALYZE with buffer statistics.

The results show that customer history has the lowest execution time among the analyzed reports, while the top-accounts report has the highest execution time.

The analysis identifies sequential scans, aggregation, sorting and temporary disk usage as areas for future performance evaluation.