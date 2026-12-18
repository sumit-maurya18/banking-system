package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class TransactionSimulationService {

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

        Instant completedAt = Instant.now();

        // Calculate benchmark metrics.
        return reportService.generateReport(
                results,
                startedAt,
                completedAt
        );
    }
}
