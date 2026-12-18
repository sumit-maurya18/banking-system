package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class SimulationRunRecoveryService {

    private static final Logger logger =
            LoggerFactory.getLogger(SimulationRunRecoveryService.class);

    private final SimulationRunRepository simulationRunRepository;

    public SimulationRunRecoveryService(
            SimulationRunRepository simulationRunRepository) {
        this.simulationRunRepository = simulationRunRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverInterruptedRuns() {

        int recoveredCount =
                simulationRunRepository.markInterruptedRunsAsFailed(
                        List.of(
                                SimulationRunStatus.QUEUED,
                                SimulationRunStatus.RUNNING
                        ),
                        SimulationRunStatus.FAILED,
                        Instant.now(),
                        "Simulation interrupted because the application "
                                + "was restarted before execution completed."
                );

        if (recoveredCount > 0) {
            logger.warn(
                    "Recovered {} interrupted simulation run(s).",
                    recoveredCount
            );
        } else {
            logger.info("No interrupted simulation runs found.");
        }
    }
}