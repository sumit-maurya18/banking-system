package com.banking.bankingSystem.config;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionExecutorConfigTest {

    private final TransactionExecutorConfig config =
            new TransactionExecutorConfig();

    @Test
    void transactionExecutor_shouldApplyConfiguredPoolSettings() {

        ThreadPoolExecutor executor =
                config.transactionExecutor(2, 4, 50, 30);

        try {
            assertThat(executor.getCorePoolSize()).isEqualTo(2);
            assertThat(executor.getMaximumPoolSize()).isEqualTo(4);
            assertThat(executor.getQueue().remainingCapacity()).isEqualTo(50);
            assertThat(executor.getKeepAliveTime(TimeUnit.SECONDS))
                    .isEqualTo(30);

            assertThat(executor.getRejectedExecutionHandler())
                    .isInstanceOf(ThreadPoolExecutor.AbortPolicy.class);

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void transactionExecutor_shouldUseBankTransactionThreadName()
            throws InterruptedException {

        ThreadPoolExecutor executor =
                config.transactionExecutor(1, 1, 5, 30);

        CountDownLatch taskCompleted = new CountDownLatch(1);
        AtomicReference<String> threadName = new AtomicReference<>();

        try {
            executor.execute(() -> {
                threadName.set(Thread.currentThread().getName());
                taskCompleted.countDown();
            });

            assertThat(taskCompleted.await(5, TimeUnit.SECONDS)).isTrue();

            assertThat(threadName.get())
                    .startsWith("bank-transaction-");

        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void transactionExecutor_shouldRejectTaskWhenCapacityIsFull()
            throws InterruptedException {

        ThreadPoolExecutor executor =
                config.transactionExecutor(1, 1, 1, 30);

        CountDownLatch firstTaskStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstTask = new CountDownLatch(1);

        try {
            // Task 1 occupies the only worker thread.
            executor.execute(() -> {
                firstTaskStarted.countDown();

                try {
                    releaseFirstTask.await();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });

            assertThat(firstTaskStarted.await(5, TimeUnit.SECONDS))
                    .isTrue();

            // Task 2 occupies the only queue slot.
            executor.execute(() -> {
            });

            // Task 3 must be rejected.
            assertThatThrownBy(() -> executor.execute(() -> {
            }))
                    .isInstanceOf(RejectedExecutionException.class);

        } finally {
            releaseFirstTask.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void transactionExecutor_shouldRejectZeroCorePoolSize() {

        assertThatThrownBy(() ->
                config.transactionExecutor(0, 4, 10, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Core pool size");
    }

    @Test
    void transactionExecutor_shouldRejectMaximumPoolSmallerThanCore() {

        assertThatThrownBy(() ->
                config.transactionExecutor(4, 2, 10, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Maximum pool size");
    }

    @Test
    void transactionExecutor_shouldRejectZeroQueueCapacity() {

        assertThatThrownBy(() ->
                config.transactionExecutor(2, 4, 0, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Queue capacity");
    }

    @Test
    void transactionExecutor_shouldRejectNegativeKeepAlive() {

        assertThatThrownBy(() ->
                config.transactionExecutor(2, 4, 10, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Keep-alive");
    }
}