# Performance Benchmarking and Analysis

## 1. Objective

Evaluate the Multi-Threaded Banking Transaction Processing System under different transaction-executor worker configurations.

The benchmark compares:
- 1 worker
- 5 workers
- 10 workers
- 20 workers

The objective is to measure throughput, transaction latency, outcome distribution, and the effect of increasing concurrency.

## 2. Benchmark Configuration

| Parameter | Value |
|---|---:|
| Total transaction requests | 50,000 |
| Worker configurations | 1, 5, 10, 20 |
| Queue capacity | 100 |
| Maximum in-flight requests | 100 |
| Fixture accounts | 100 |
| Initial fixture balance | ₹100,000 |
| Executor keep-alive | 60 seconds |
| Maximum retry attempts | 3 |
| Retry delay during benchmarks | 25 ms |

The core and maximum transaction-executor pool sizes were set to the same worker count for each run.

Each worker configuration was executed in a separate application run. Fixture balances were reset before comparable runs.

SQL statement logging and SQL formatting were disabled during measurement.

**Configuration distinction:** The benchmark results below were collected with a 30 ms retry delay. The current application default has subsequently been restored to 25 ms. The results must not be interpreted as measurements of the 25 ms configuration.

## 3. Benchmark Results

All four runs reconciled to 50,000 transaction outcomes.

| Metric | 1 Worker | 5 Workers | 10 Workers | 20 Workers |
|---|---:|---:|---:|---:|
| Successful transactions | 49,189 | 49,175 | 49,027 | 49,243 |
| Business-rejected transactions | 811 | 820 | 946 | 670 |
| Processing failures | 0 | 0 | 0 | 0 |
| Executor rejections | 0 | 0 | 0 | 0 |
| Exceptional outcomes | 0 | 5 | 27 | 87 |
| Duration (seconds) | 126.109 | 47.043 | 36.928 | 33.746 |
| Attempted TPS | 396.48 | 1,062.85 | 1,353.97 | 1,481.61 |
| Average latency (ms) | 251.84 | 93.82 | 69.51 | 66.61 |
| P95 latency (ms) | 378.79 | 133.02 | 108.65 | 121.12 |
| P99 latency (ms) | 522.54 | 161.29 | 158.26 | 219.96 |

Attempted TPS is calculated using all transaction outcomes, not only successful transactions.

Business rejections represent expected business-level outcomes and are distinct from technical exceptions.

## 4. Run Identifiers

| Worker Configuration | Simulation Run ID |
|---|---|
| 1 worker | `2d49a5a7-0c6a-4a13-a90a-cc513dca5acb` |
| 5 workers | `788a9e6e-1f79-41ef-bb6e-bd3bbfc4e55e` |
| 10 workers | `16b03d75-78ec-41da-b011-b02634c3dc27` |
| 20 workers | `faaf578d-46ee-4a3f-a11e-1606b374ae76` |

## 5. Analysis

### Throughput

Throughput increased as the worker count increased.

- 1 worker achieved 396.48 attempted TPS.
- 5 workers achieved 1,062.85 attempted TPS.
- 10 workers achieved 1,353.97 attempted TPS.
- 20 workers achieved the highest throughput at 1,481.61 attempted TPS.

The 20-worker configuration improved attempted throughput by approximately 9.4% compared with 10 workers.

### Latency

The 20-worker configuration achieved the lowest average latency at 66.61 ms.

However, the 10-worker configuration achieved the best tail latency:
- P95: 108.65 ms
- P99: 158.26 ms

At 20 workers, P95 increased to 121.12 ms and P99 increased to 219.96 ms.

This indicates that the additional concurrency improved aggregate throughput but did not improve tail latency.

### Exceptional Outcomes

Exceptional outcomes increased with worker count:

- 1 worker: 0
- 5 workers: 5
- 10 workers: 27
- 20 workers: 87

The 87 exceptional outcomes in the 20-worker run were identified in the application logs as `ObjectOptimisticLockingFailureException` instances caused by conflicting version-guarded account updates.

These are optimistic-locking conflicts. They must not be classified as business rejections or executor rejections.

The benchmark results establish the observed exception counts. They do not, by themselves, establish how many retry attempts were executed or exhausted.

## 6. Findings

| Configuration | Observation |
|---|---|
| 1 worker | No exceptional outcomes, but lowest throughput and highest latency |
| 5 workers | Significant throughput improvement with relatively few exceptional outcomes |
| 10 workers | Strong throughput with the best P95 and P99 latency among the tested configurations |
| 20 workers | Highest throughput and lowest average latency, but more optimistic-locking exceptions and worse tail latency than 10 workers |

### Benchmark Interpretation

The 20-worker configuration is the throughput leader in this workload.

The 10-worker configuration provides a more balanced result, with lower tail latency and fewer exceptional outcomes than 20 workers.

The benchmark does not establish a universally optimal worker count. The result depends on workload distribution, account contention, database capacity, and system configuration.

## 7. Retry Policy

The Day 11 implementation uses configurable fixed-delay optimistic-lock retries.

Current application defaults:

```properties
banking.transaction.retry.max-attempts=3
banking.transaction.retry.delay-ms=25