package com.banking.bankingSystem.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
public class TransactionExecutorConfig {

    @Bean(name = "transactionExecutor", destroyMethod = "shutdown")
    public ThreadPoolExecutor transactionExecutor(

            @Value("${banking.transaction.executor.core-pool-size:4}")
            int corePoolSize,

            @Value("${banking.transaction.executor.max-pool-size:8}")
            int maxPoolSize,

            @Value("${banking.transaction.executor.queue-capacity:100}")
            int queueCapacity,

            @Value("${banking.transaction.executor.keep-alive-seconds:60}")
            long keepAliveSeconds) {

        // Validate executor configuration
        if (corePoolSize <= 0) {
            throw new IllegalArgumentException(
                    "Core pool size must be greater than zero."
            );
        }

        if (maxPoolSize < corePoolSize) {
            throw new IllegalArgumentException(
                    "Maximum pool size cannot be smaller than core pool size."
            );
        }

        if (queueCapacity <= 0) {
            throw new IllegalArgumentException(
                    "Queue capacity must be greater than zero."
            );
        }

        if (keepAliveSeconds < 0) {
            throw new IllegalArgumentException(
                    "Keep-alive time cannot be negative."
            );
        }

        AtomicInteger threadCounter = new AtomicInteger(1);

        ThreadFactory defaultThreadFactory =
                Executors.defaultThreadFactory();

        ThreadFactory namedThreadFactory = task -> {

            Thread thread = defaultThreadFactory.newThread(task);

            thread.setName(
                    "bank-transaction-"
                            + threadCounter.getAndIncrement()
            );

            return thread;
        };

        return new ThreadPoolExecutor(
                corePoolSize,
                maxPoolSize,
                keepAliveSeconds,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                namedThreadFactory,
                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}