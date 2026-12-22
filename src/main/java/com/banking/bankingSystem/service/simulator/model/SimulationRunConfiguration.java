package com.banking.bankingSystem.service.simulator.model;

import java.math.BigDecimal;
import java.util.Objects;

public record SimulationRunConfiguration(
        int totalTransactions,
        int fixtureAccountCount,
        BigDecimal initialBalance,
        SimulationExecutorConfiguration executorConfiguration
) {

    public SimulationRunConfiguration {

        if (totalTransactions <= 0) {
            throw new IllegalArgumentException(
                    "Total transactions must be greater than zero."
            );
        }

        if (fixtureAccountCount < 2) {
            throw new IllegalArgumentException(
                    "At least two fixture accounts are required."
            );
        }

        Objects.requireNonNull(
                initialBalance,
                "Initial balance cannot be null."
        );

        if (initialBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Initial balance must be positive."
            );
        }

        if (initialBalance.stripTrailingZeros().scale() > 2
                || initialBalance.precision()
                - initialBalance.scale() > 17) {
            throw new IllegalArgumentException(
                    "Initial balance exceeds account precision limits."
            );
        }

        Objects.requireNonNull(
                executorConfiguration,
                "Executor configuration cannot be null."
        );
    }
}