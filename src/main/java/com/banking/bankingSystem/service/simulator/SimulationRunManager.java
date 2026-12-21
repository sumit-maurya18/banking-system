package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.entity.SimulationRun;
import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.slf4j.MDC;
import java.util.Map;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class SimulationRunManager {

    private final TransactionSimulationService simulationService;
    private final SimulatorProperties simulatorProperties;
    private final SimulationRunRepository simulationRunRepository;
    private final Executor simulationRunnerExecutor;
    private final SimulatorFixtureService simulatorFixtureService;
    private final ThreadPoolExecutor transactionExecutor;
    private final int transactionQueueCapacity;

    /*
     * Shared execution guard.
     * Prevents a simulation and fixture reset from running simultaneously.
     */
    private final AtomicBoolean simulationRunning = new AtomicBoolean(false);

    public SimulationRunManager(
            TransactionSimulationService simulationService,
            SimulatorProperties simulatorProperties,
            SimulationRunRepository simulationRunRepository,
            @Qualifier("simulationRunnerExecutor")
            Executor simulationRunnerExecutor,
            SimulatorFixtureService simulatorFixtureService,
            @Qualifier("transactionExecutor")
            ThreadPoolExecutor transactionExecutor,
            @Value("${banking.transaction.executor.queue-capacity:100}")
            int transactionQueueCapacity) {

        this.simulationService = simulationService;
        this.simulatorProperties = simulatorProperties;
        this.simulationRunRepository = simulationRunRepository;
        this.simulationRunnerExecutor = simulationRunnerExecutor;
        this.simulatorFixtureService = simulatorFixtureService;
        this.transactionExecutor = transactionExecutor;
        this.transactionQueueCapacity = transactionQueueCapacity;
    }

    /**
     * Starts an asynchronous simulation run.
     */
    public SimulationRunSnapshot startRun() {

        if (!simulatorProperties.isEnabled()) {
            throw new IllegalStateException(
                    "Transaction simulator is disabled."
            );
        }

        if (!simulationRunning.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Another simulation or fixture operation is already running."
            );
        }

        try {
            String runId = UUID.randomUUID().toString();

            int requestedTransactions =
                    simulatorProperties.getTotalTransactions();

            SimulationExecutorConfiguration executorConfiguration =
                    getExecutorConfiguration();

            SimulationRunSnapshot queuedRun = new SimulationRunSnapshot(
                    runId,
                    SimulationRunStatus.QUEUED,
                    requestedTransactions,
                    null,
                    null,
                    null,
                    null,
                    executorConfiguration
            );

            // Persist the run before submitting asynchronous execution.
            simulationRunRepository.save(
                    SimulationRun.fromSnapshot(queuedRun)
            );

            try {
                simulationRunnerExecutor.execute(
                        () -> executeRun(
                                runId,
                                requestedTransactions,
                                executorConfiguration
                        )
                );

            } catch (RuntimeException submissionException) {

                String failureMessage =
                        submissionException instanceof RejectedExecutionException
                                ? "Simulation runner is busy. "
                                + getFailureMessage(submissionException)
                                : getFailureMessage(submissionException);

                SimulationRunSnapshot failedRun =
                        new SimulationRunSnapshot(
                                runId,
                                SimulationRunStatus.FAILED,
                                requestedTransactions,
                                null,
                                Instant.now(),
                                null,
                                failureMessage,
                                executorConfiguration
                        );

                try {
                    saveSnapshot(failedRun);
                } catch (RuntimeException persistenceException) {
                    submissionException.addSuppressed(persistenceException);
                    throw submissionException;
                } finally {
                    // Release the guard even if failure persistence throws.
                    simulationRunning.set(false);
                }

                return failedRun;
            }

            return queuedRun;

        } catch (RuntimeException exception) {
            // Also covers initial persistence and submission failures.
            simulationRunning.set(false);
            throw exception;
        }
    }

    /**
     * Explicitly resets simulator fixture account balances.
     */
    public int resetFixtures() {

        if (!simulationRunning.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Cannot reset simulator fixtures while another "
                            + "simulation or fixture operation is running."
            );
        }

        try {
            return simulatorFixtureService.resetFixtures();

        } finally {
            simulationRunning.set(false);
        }
    }

    /**
     * Executes the simulation asynchronously.
     */
    private void executeRun(
            String runId,
            int requestedTransactions,
            SimulationExecutorConfiguration executorConfiguration) {

        Instant startedAt = null;

        // Preserve any MDC context already present on the simulation runner.
        Map<String, String> previousContext = MDC.getCopyOfContextMap();

        try {
            // Attach this simulation's unique ID to the execution context.
            MDC.put("simulationId", runId);

            startedAt = Instant.now();

            SimulationRunSnapshot runningRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.RUNNING,
                            requestedTransactions,
                            startedAt,
                            null,
                            null,
                            null,
                            executorConfiguration
                    );

            saveSnapshot(runningRun);

            // TransactionProcessingService will capture simulationId
            // when TransactionSubmissionService submits each transaction.
            SimulationReport report =
                    simulationService.runSimulation();

            SimulationRunSnapshot completedRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.COMPLETED,
                            requestedTransactions,
                            startedAt,
                            Instant.now(),
                            report,
                            null,
                            executorConfiguration
                    );

            saveSnapshot(completedRun);

        } catch (Exception exception) {

            SimulationRunSnapshot failedRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.FAILED,
                            requestedTransactions,
                            startedAt,
                            Instant.now(),
                            null,
                            getFailureMessage(exception),
                            executorConfiguration
                    );

            saveSnapshot(failedRun);

        } finally {

            // Prevent simulation context from leaking into reused threads.
            MDC.clear();

            // Restore the runner's original context.
            if (previousContext != null) {
                MDC.setContextMap(previousContext);
            }

            // Always release the execution slot.
            simulationRunning.set(false);
        }
    }

    /**
     * Captures the actual production transaction executor configuration.
     */
    private SimulationExecutorConfiguration getExecutorConfiguration() {

        return new SimulationExecutorConfiguration(
                transactionExecutor.getCorePoolSize(),
                transactionExecutor.getMaximumPoolSize(),
                transactionQueueCapacity,
                transactionExecutor.getKeepAliveTime(TimeUnit.SECONDS),
                simulatorProperties.getMaxInFlight()
        );
    }

    private String getFailureMessage(Throwable exception) {

        return exception.getMessage() != null
                ? exception.getMessage()
                : exception.getClass().getSimpleName();
    }

    /**
     * Updates the persisted simulation run.
     */
    private void saveSnapshot(SimulationRunSnapshot snapshot) {

        SimulationRun run = simulationRunRepository.findById(
                snapshot.runId()
        ).orElseThrow(() -> new IllegalStateException(
                "Simulation run not found: " + snapshot.runId()
        ));

        run.updateFromSnapshot(snapshot);

        simulationRunRepository.save(run);
    }

    /**
     * Retrieves a simulation run by ID.
     */
    public Optional<SimulationRunSnapshot> getRun(String runId) {

        return simulationRunRepository.findById(runId)
                .map(SimulationRun::toSnapshot);
    }
}