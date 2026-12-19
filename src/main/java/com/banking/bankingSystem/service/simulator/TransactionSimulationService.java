package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TransactionSimulationService {

    private static final Logger log =
            LoggerFactory.getLogger(TransactionSimulationService.class);

    private final SimulatorProperties simulatorProperties;
    private final SimulatorFixtureService fixtureService;
    private final TransactionWorkloadGenerator workloadGenerator;
    private final SimulationSubmissionCoordinator submissionCoordinator;
    private final SimulationReportService reportService;

    public TransactionSimulationService(
            SimulatorProperties simulatorProperties,
            SimulatorFixtureService fixtureService,
            TransactionWorkloadGenerator workloadGenerator,
            SimulationSubmissionCoordinator submissionCoordinator,
            SimulationReportService reportService) {

        this.simulatorProperties = simulatorProperties;
        this.fixtureService = fixtureService;
        this.workloadGenerator = workloadGenerator;
        this.submissionCoordinator = submissionCoordinator;
        this.reportService = reportService;
    }

    public SimulationReport runSimulation() {

        if (!simulatorProperties.isEnabled()) {
            throw new IllegalStateException(
                    "Transaction simulator is disabled."
            );
        }

        int totalTransactions =
                simulatorProperties.getTotalTransactions();

        if (totalTransactions <= 0) {
            throw new IllegalArgumentException(
                    "Total transactions must be positive."
            );
        }

        // Prepare dedicated simulator accounts.
        List<Long> accountIds = fixtureService.prepareFixtures();

        // Generate the workload before starting benchmark timing.
        List<SimulatedTransactionRequest> requests =
                workloadGenerator.generate(totalTransactions, accountIds);

        Instant startedAt = Instant.now();

        // Submit and collect all transaction execution results.
        List<TransactionExecutionResult> results =
                submissionCoordinator.submitAll(requests);

        // Log aggregated details of exceptional transaction outcomes.
        logExceptionalSummary(results);

        Instant completedAt = Instant.now();

        // Calculate benchmark metrics.
        return reportService.generateReport(
                results,
                startedAt,
                completedAt
        );
    }

    private void logExceptionalSummary(
            List<TransactionExecutionResult> results) {

        Map<String, Long> exceptionCounts = results.stream()
                .filter(result ->
                        result.outcome() == SimulationOutcome.EXCEPTIONAL)
                .collect(Collectors.groupingBy(
                        result -> {
                            String type = result.errorType() == null
                                    ? "UnknownException"
                                    : result.errorType();

                            String message = result.errorMessage() == null
                                    ? "<no message>"
                                    : result.errorMessage();

                            return type + " | " + message;
                        },
                        Collectors.counting()
                ));

        if (exceptionCounts.isEmpty()) {
            log.info(
                    "Simulation completed without exceptional transaction outcomes."
            );
            return;
        }

        long totalExceptional = exceptionCounts.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        log.warn(
                "Simulation produced {} exceptional transaction outcomes. Breakdown: {}",
                totalExceptional,
                exceptionCounts
        );
    }
}