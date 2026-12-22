package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.entity.SimulationRun;
import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.SimulationRunConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class SimulationRunManager {

    private final TransactionSimulationService simulationService;
    private final SimulatorProperties simulatorProperties;
    private final SimulationRunRepository simulationRunRepository;
    private final Executor simulationRunnerExecutor;
    private final SimulatorFixtureService simulatorFixtureService;

    private final int defaultCorePoolSize;
    private final int defaultMaxPoolSize;
    private final int defaultQueueCapacity;
    private final long defaultKeepAliveSeconds;

    private final AtomicBoolean simulationRunning = new AtomicBoolean(false);

    public SimulationRunManager(
            TransactionSimulationService simulationService,
            SimulatorProperties simulatorProperties,
            SimulationRunRepository simulationRunRepository,
            @Qualifier("simulationRunnerExecutor")
            Executor simulationRunnerExecutor,
            SimulatorFixtureService simulatorFixtureService,
            @Value("${banking.simulator.executor.core-pool-size:5}")
            int defaultCorePoolSize,
            @Value("${banking.simulator.executor.max-pool-size:5}")
            int defaultMaxPoolSize,
            @Value("${banking.simulator.executor.queue-capacity:100}")
            int defaultQueueCapacity,
            @Value("${banking.simulator.executor.keep-alive-seconds:60}")
            long defaultKeepAliveSeconds) {

        this.simulationService = simulationService;
        this.simulatorProperties = simulatorProperties;
        this.simulationRunRepository = simulationRunRepository;
        this.simulationRunnerExecutor = simulationRunnerExecutor;
        this.simulatorFixtureService = simulatorFixtureService;

        this.defaultCorePoolSize = defaultCorePoolSize;
        this.defaultMaxPoolSize = defaultMaxPoolSize;
        this.defaultQueueCapacity = defaultQueueCapacity;
        this.defaultKeepAliveSeconds = defaultKeepAliveSeconds;

        validateDefaultExecutorConfiguration();
    }

    /**
     * Starts a simulation using application-configured defaults.
     */
    public SimulationRunSnapshot startRun() {

        SimulationExecutorConfiguration executorConfiguration =
                getDefaultExecutorConfiguration();

        SimulationRunConfiguration configuration =
                new SimulationRunConfiguration(
                        simulatorProperties.getTotalTransactions(),
                        simulatorProperties.getFixtureAccountCount(),
                        simulatorProperties.getInitialBalance(),
                        executorConfiguration
                );

        return startRun(configuration);
    }

    /**
     * Starts a simulation using the supplied run-specific configuration.
     */
    public SimulationRunSnapshot startRun(
            SimulationRunConfiguration configuration) {

        if (!simulatorProperties.isEnabled()) {
            throw new IllegalStateException(
                    "Transaction simulator is disabled."
            );
        }

        if (configuration == null) {
            throw new IllegalArgumentException(
                    "Simulation configuration is required."
            );
        }

        if (!simulationRunning.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Another simulation or fixture operation is already running."
            );
        }

        try {
            String runId = UUID.randomUUID().toString();

            SimulationExecutorConfiguration executorConfiguration =
                    configuration.executorConfiguration();

            SimulationRunSnapshot queuedRun = new SimulationRunSnapshot(
                    runId,
                    SimulationRunStatus.QUEUED,
                    configuration.totalTransactions(),
                    null,
                    null,
                    null,
                    null,
                    executorConfiguration,
                    configuration.fixtureAccountCount(),
                    configuration.initialBalance()
            );

            simulationRunRepository.save(
                    SimulationRun.fromSnapshot(queuedRun)
            );

            try {
                simulationRunnerExecutor.execute(
                        () -> executeRun(runId, configuration)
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
                                configuration.totalTransactions(),
                                null,
                                Instant.now(),
                                null,
                                failureMessage,
                                executorConfiguration,
                                configuration.fixtureAccountCount(),
                                configuration.initialBalance()
                        );

                try {
                    saveSnapshot(failedRun);
                } catch (RuntimeException persistenceException) {
                    submissionException.addSuppressed(persistenceException);
                    throw submissionException;
                } finally {
                    simulationRunning.set(false);
                }

                return failedRun;
            }

            return queuedRun;

        } catch (RuntimeException exception) {
            simulationRunning.set(false);
            throw exception;
        }
    }

    /**
     * Resets simulator fixture account balances.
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
     * Executes a simulation using its own bounded transaction executor.
     */
    private void executeRun(
            String runId,
            SimulationRunConfiguration configuration) {

        Instant startedAt = null;
        ThreadPoolExecutor simulationExecutor = null;

        Map<String, String> previousContext = MDC.getCopyOfContextMap();

        try {
            MDC.put("simulationId", runId);

            startedAt = Instant.now();

            SimulationExecutorConfiguration executorConfiguration =
                    configuration.executorConfiguration();

            SimulationRunSnapshot runningRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.RUNNING,
                            configuration.totalTransactions(),
                            startedAt,
                            null,
                            null,
                            null,
                            executorConfiguration,
                            configuration.fixtureAccountCount(),
                            configuration.initialBalance()
                    );

            saveSnapshot(runningRun);

            simulationExecutor = createSimulationExecutor(
                    runId,
                    executorConfiguration
            );

            SimulationReport report = simulationService.runSimulation(
                    configuration,
                    simulationExecutor
            );

            SimulationRunSnapshot completedRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.COMPLETED,
                            configuration.totalTransactions(),
                            startedAt,
                            Instant.now(),
                            report,
                            null,
                            executorConfiguration,
                            configuration.fixtureAccountCount(),
                            configuration.initialBalance()
                    );

            saveSnapshot(completedRun);

        } catch (Exception exception) {

            SimulationRunSnapshot failedRun =
                    new SimulationRunSnapshot(
                            runId,
                            SimulationRunStatus.FAILED,
                            configuration.totalTransactions(),
                            startedAt,
                            Instant.now(),
                            null,
                            getFailureMessage(exception),
                            configuration.executorConfiguration(),
                            configuration.fixtureAccountCount(),
                            configuration.initialBalance()
                    );

            saveSnapshot(failedRun);

        } finally {

            shutdownSimulationExecutor(simulationExecutor);

            MDC.clear();

            if (previousContext != null) {
                MDC.setContextMap(previousContext);
            }

            simulationRunning.set(false);
        }
    }

    private ThreadPoolExecutor createSimulationExecutor(
            String runId,
            SimulationExecutorConfiguration configuration) {

        AtomicInteger threadNumber = new AtomicInteger(1);

        ThreadFactory threadFactory = task -> {
            Thread thread = new Thread(
                    task,
                    "bank-simulation-" + runId + "-"
                            + threadNumber.getAndIncrement()
            );
            thread.setDaemon(false);
            return thread;
        };

        return new ThreadPoolExecutor(
                configuration.corePoolSize(),
                configuration.maxPoolSize(),
                configuration.keepAliveSeconds(),
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(configuration.queueCapacity()),
                threadFactory,
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    private void shutdownSimulationExecutor(
            ThreadPoolExecutor executor) {

        if (executor == null) {
            return;
        }

        executor.shutdown();

        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                executor.shutdownNow();

                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    // The executor could not terminate within the timeout.
                    // Its threads are daemon-independent and shutdown was requested.
                }
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private SimulationExecutorConfiguration getDefaultExecutorConfiguration() {
        return new SimulationExecutorConfiguration(
                defaultCorePoolSize,
                defaultMaxPoolSize,
                defaultQueueCapacity,
                defaultKeepAliveSeconds,
                simulatorProperties.getMaxInFlight()
        );
    }

    private void validateDefaultExecutorConfiguration() {

        if (defaultCorePoolSize <= 0
                || defaultMaxPoolSize < defaultCorePoolSize
                || defaultQueueCapacity <= 0
                || defaultKeepAliveSeconds < 0) {
            throw new IllegalArgumentException(
                    "Invalid default simulation executor configuration."
            );
        }
    }

    private String getFailureMessage(Throwable exception) {
        return exception.getMessage() != null
                ? exception.getMessage()
                : exception.getClass().getSimpleName();
    }

    private void saveSnapshot(SimulationRunSnapshot snapshot) {

        SimulationRun run = simulationRunRepository.findById(
                snapshot.runId()
        ).orElseThrow(() -> new IllegalStateException(
                "Simulation run not found: " + snapshot.runId()
        ));

        run.updateFromSnapshot(snapshot);

        simulationRunRepository.save(run);
    }

    public Optional<SimulationRunSnapshot> getRun(String runId) {
        return simulationRunRepository.findById(runId)
                .map(SimulationRun::toSnapshot);
    }
}