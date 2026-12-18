package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SimulationRunRetentionService {

    private static final Logger logger =
            LoggerFactory.getLogger(SimulationRunRetentionService.class);

    private static final List<SimulationRunStatus> RETAINABLE_STATUSES =
            List.of(
                    SimulationRunStatus.COMPLETED,
                    SimulationRunStatus.FAILED
            );

    private final SimulationRunRepository simulationRunRepository;
    private final SimulatorProperties simulatorProperties;

    public SimulationRunRetentionService(
            SimulationRunRepository simulationRunRepository,
            SimulatorProperties simulatorProperties) {

        this.simulationRunRepository = simulationRunRepository;
        this.simulatorProperties = simulatorProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void cleanupExpiredRunsAtStartup() {
        logger.info("Starting simulation run-history retention cleanup.");
        deleteExpiredRuns();
    }

    @Scheduled(cron = "${banking.simulator.cleanup-cron:0 0 2 * * *}")
    @Transactional
    public void cleanupExpiredRunsOnSchedule() {
        logger.info("Executing scheduled simulation run-history cleanup.");
        deleteExpiredRuns();
    }

    private void deleteExpiredRuns() {

        int retentionDays = simulatorProperties.getRetentionDays();

        if (retentionDays <= 0) {
            throw new IllegalStateException(
                    "Simulator retention days must be greater than zero."
            );
        }

        Instant cutoff = Instant.now()
                .minus(retentionDays, ChronoUnit.DAYS);

        int deletedCount =
                simulationRunRepository.deleteExpiredRuns(
                        RETAINABLE_STATUSES,
                        cutoff
                );

        logger.info(
                "Simulation retention cleanup completed. "
                        + "Retention: {} days, deleted records: {}",
                retentionDays,
                deletedCount
        );
    }
}