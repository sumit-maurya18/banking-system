package com.banking.bankingSystem.service.simulator.model;

public record SimulationExecutorConfiguration(
        int corePoolSize,
        int maxPoolSize,
        int queueCapacity,
        long keepAliveSeconds,
        int maxInFlight
) {
    public SimulationExecutorConfiguration {
        if (corePoolSize <= 0) {
            throw new IllegalArgumentException(
                    "Core pool size must be greater than zero"
            );
        }

        if (maxPoolSize < corePoolSize) {
            throw new IllegalArgumentException(
                    "Maximum pool size cannot be less than core pool size"
            );
        }

        if (queueCapacity <= 0) {
            throw new IllegalArgumentException(
                    "Queue capacity must be greater than zero"
            );
        }

        if (keepAliveSeconds < 0) {
            throw new IllegalArgumentException(
                    "Keep alive seconds cannot be negative"
            );
        }

        if (maxInFlight <= 0) {
            throw new IllegalArgumentException(
                    "Maximum in-flight transactions must be greater than zero"
            );
        }
    }
}