package com.banking.bankingSystem.dto.request;

import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationRunConfiguration;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SimulationRunRequest(

        @NotNull
        @Min(1)
        @Max(50000)
        Integer totalTransactions,

        @NotNull
        @Min(2)
        @Max(1000)
        Integer fixtureAccountCount,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 17, fraction = 2)
        BigDecimal initialBalance,

        @NotNull
        @Min(1)
        @Max(20)
        Integer workerCount,

        @NotNull
        @Min(1)
        @Max(10000)
        Integer queueCapacity,

        @NotNull
        @Min(0)
        @Max(3600)
        Long keepAliveSeconds,

        @NotNull
        @Min(1)
        @Max(50000)
        Integer maxInFlight

) {

    public SimulationRunConfiguration toConfiguration() {

        SimulationExecutorConfiguration executorConfiguration =
                new SimulationExecutorConfiguration(
                        workerCount,
                        workerCount,
                        queueCapacity,
                        keepAliveSeconds,
                        maxInFlight
                );

        return new SimulationRunConfiguration(
                totalTransactions,
                fixtureAccountCount,
                initialBalance,
                executorConfiguration
        );
    }
}