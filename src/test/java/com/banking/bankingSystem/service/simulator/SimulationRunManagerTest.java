package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.entity.SimulationRun;
import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SimulationRunManagerTest {

    @Mock
    private TransactionSimulationService simulationService;

    @Mock
    private SimulatorProperties simulatorProperties;

    @Mock
    private SimulationRunRepository simulationRunRepository;

    @Mock
    private SimulatorFixtureService simulatorFixtureService;

    private final Map<String, SimulationRun> storedRuns =
            new ConcurrentHashMap<>();

    private final Deque<Runnable> queuedTasks = new ArrayDeque<>();

    private SimulationRunManager simulationRunManager;

    @BeforeEach
    void setUp() {

        storedRuns.clear();
        queuedTasks.clear();

        lenient().when(simulatorProperties.isEnabled()).thenReturn(true);
        lenient().when(simulatorProperties.getTotalTransactions()).thenReturn(100);
        lenient().when(simulatorProperties.getFixtureAccountCount()).thenReturn(10);
        lenient().when(simulatorProperties.getInitialBalance())
                .thenReturn(new BigDecimal("100000.00"));
        lenient().when(simulatorProperties.getMaxInFlight()).thenReturn(100);

        lenient().when(simulationRunRepository.save(any(SimulationRun.class)))
                .thenAnswer(invocation -> {
                    SimulationRun run = invocation.getArgument(0);
                    storedRuns.put(run.getRunId(), run);
                    return run;
                });

        lenient().when(simulationRunRepository.findById(anyString()))
                .thenAnswer(invocation ->
                        Optional.ofNullable(
                                storedRuns.get(invocation.getArgument(0))
                        )
                );

        // Controlled executor allows deterministic asynchronous testing.
        Executor controlledExecutor = queuedTasks::add;

        simulationRunManager = new SimulationRunManager(
                simulationService,
                simulatorProperties,
                simulationRunRepository,
                controlledExecutor,
                simulatorFixtureService,
                5,
                5,
                100,
                60L
        );
    }

    @Test
    void startRun_shouldPersistCompletedRun() {

        when(simulationService.runSimulation(any(), any(ThreadPoolExecutor.class)))
                .thenReturn(createReport());

        SimulationRunSnapshot queuedRun =
                simulationRunManager.startRun();

        assertEquals(SimulationRunStatus.QUEUED, queuedRun.status());
        assertNotNull(storedRuns.get(queuedRun.runId()));

        assertExecutorConfiguration(queuedRun.executorConfiguration());

        executeQueuedTask();

        SimulationRunSnapshot completedRun =
                simulationRunManager.getRun(queuedRun.runId())
                        .orElseThrow();

        assertEquals(SimulationRunStatus.COMPLETED, completedRun.status());
        assertEquals(100, completedRun.requestedTransactions());
        assertNotNull(completedRun.report());

        assertEquals(100L, completedRun.report().totalTransactions());

        assertExecutorConfiguration(completedRun.executorConfiguration());

        assertEquals(10, completedRun.fixtureAccountCount());
        assertEquals(
                new BigDecimal("100000.00"),
                completedRun.initialBalance()
        );

        verify(simulationService).runSimulation(
                any(),
                any(ThreadPoolExecutor.class)
        );
    }

    @Test
    void startRun_shouldPersistFailedRunWhenSimulationThrows() {

        when(simulationService.runSimulation(any(), any(ThreadPoolExecutor.class)))
                .thenThrow(new IllegalStateException(
                        "Simulation execution failed."
                ));

        SimulationRunSnapshot queuedRun =
                simulationRunManager.startRun();

        assertEquals(SimulationRunStatus.QUEUED, queuedRun.status());

        executeQueuedTask();

        SimulationRunSnapshot failedRun =
                simulationRunManager.getRun(queuedRun.runId())
                        .orElseThrow();

        assertEquals(SimulationRunStatus.FAILED, failedRun.status());

        assertEquals(
                "Simulation execution failed.",
                failedRun.errorMessage()
        );

        assertNotNull(failedRun.startedAt());
        assertNotNull(failedRun.completedAt());

        assertFalse(
                failedRun.completedAt().isBefore(failedRun.startedAt())
        );

        assertExecutorConfiguration(failedRun.executorConfiguration());
    }

    @Test
    void getRun_shouldReturnPersistedRun() {

        when(simulationService.runSimulation(any(), any(ThreadPoolExecutor.class)))
                .thenReturn(createReport());

        SimulationRunSnapshot queuedRun =
                simulationRunManager.startRun();

        executeQueuedTask();

        Optional<SimulationRunSnapshot> result =
                simulationRunManager.getRun(queuedRun.runId());

        assertTrue(result.isPresent());

        assertEquals(
                queuedRun.runId(),
                result.orElseThrow().runId()
        );

        assertEquals(
                SimulationRunStatus.COMPLETED,
                result.orElseThrow().status()
        );

        assertExecutorConfiguration(
                result.orElseThrow().executorConfiguration()
        );
    }

    @Test
    void getRun_shouldReturnEmptyForUnknownRunId() {

        Optional<SimulationRunSnapshot> result =
                simulationRunManager.getRun("unknown-run-id");

        assertTrue(result.isEmpty());
    }

    @Test
    void startRun_shouldRejectWhenSimulatorIsDisabled() {

        when(simulatorProperties.isEnabled()).thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> simulationRunManager.startRun()
        );
    }

    @Test
    void resetFixtures_shouldDelegateToFixtureService() {

        when(simulatorFixtureService.resetFixtures()).thenReturn(100);

        int resetCount = simulationRunManager.resetFixtures();

        assertEquals(100, resetCount);

        verify(simulatorFixtureService).resetFixtures();
    }

    @Test
    void resetFixtures_shouldRejectWhileSimulationIsQueued() {

        simulationRunManager.startRun();

        assertThrows(
                IllegalStateException.class,
                () -> simulationRunManager.resetFixtures()
        );

        assertEquals(1, queuedTasks.size());
    }

    @Test
    void startRun_shouldPersistFailedRunWhenExecutorRejectsSubmission() {

        Executor rejectingExecutor = command -> {
            throw new RejectedExecutionException("Executor queue is full.");
        };

        simulationRunManager = new SimulationRunManager(
                simulationService,
                simulatorProperties,
                simulationRunRepository,
                rejectingExecutor,
                simulatorFixtureService,
                5,
                5,
                100,
                60L
        );

        SimulationRunSnapshot failedRun =
                simulationRunManager.startRun();

        assertEquals(SimulationRunStatus.FAILED, failedRun.status());

        assertEquals(100, failedRun.requestedTransactions());
        assertNotNull(failedRun.completedAt());
        assertTrue(failedRun.errorMessage().contains("Executor queue is full."));

        assertExecutorConfiguration(failedRun.executorConfiguration());

        SimulationRun persistedRun = storedRuns.get(failedRun.runId());

        assertNotNull(persistedRun);
        assertEquals(SimulationRunStatus.FAILED, persistedRun.getStatus());

        // Verify that the execution guard was released.
        when(simulatorFixtureService.resetFixtures()).thenReturn(100);

        assertEquals(100, simulationRunManager.resetFixtures());
    }

    @Test
    void startRun_shouldPersistFailedRunWhenExecutorThrowsUnexpectedRuntimeException() {

        Executor failingExecutor = command -> {
            throw new IllegalStateException("Executor initialization failed.");
        };

        simulationRunManager = new SimulationRunManager(
                simulationService,
                simulatorProperties,
                simulationRunRepository,
                failingExecutor,
                simulatorFixtureService,
                5,
                5,
                100,
                60L
        );

        SimulationRunSnapshot failedRun =
                simulationRunManager.startRun();

        assertEquals(SimulationRunStatus.FAILED, failedRun.status());

        assertEquals(
                "Executor initialization failed.",
                failedRun.errorMessage()
        );

        assertNotNull(failedRun.completedAt());

        assertExecutorConfiguration(failedRun.executorConfiguration());

        assertEquals(
                SimulationRunStatus.FAILED,
                storedRuns.get(failedRun.runId()).getStatus()
        );

        // The guard must be available after submission failure.
        when(simulatorFixtureService.resetFixtures()).thenReturn(100);

        assertEquals(100, simulationRunManager.resetFixtures());
    }

    @Test
    void resetFixtures_shouldReleaseExecutionGuardWhenResetFails() {

        when(simulatorFixtureService.resetFixtures())
                .thenThrow(new IllegalStateException("Fixture reset failed."));

        assertThrows(
                IllegalStateException.class,
                () -> simulationRunManager.resetFixtures()
        );

        // A new simulation must be accepted after the failed reset.
        SimulationRunSnapshot queuedRun =
                simulationRunManager.startRun();

        assertEquals(SimulationRunStatus.QUEUED, queuedRun.status());

        assertEquals(1, queuedTasks.size());
    }

    @Test
    void startRun_shouldRejectWhileFixtureResetIsRunning() throws Exception {

        java.util.concurrent.CountDownLatch resetStarted =
                new java.util.concurrent.CountDownLatch(1);

        java.util.concurrent.CountDownLatch allowResetToFinish =
                new java.util.concurrent.CountDownLatch(1);

        when(simulatorFixtureService.resetFixtures())
                .thenAnswer(invocation -> {
                    resetStarted.countDown();

                    if (!allowResetToFinish.await(
                            5,
                            TimeUnit.SECONDS
                    )) {
                        throw new IllegalStateException(
                                "Reset test timed out."
                        );
                    }

                    return 100;
                });

        Thread resetThread = new Thread(
                simulationRunManager::resetFixtures
        );

        resetThread.start();

        try {
            assertTrue(
                    resetStarted.await(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            assertThrows(
                    IllegalStateException.class,
                    () -> simulationRunManager.startRun()
            );

        } finally {
            allowResetToFinish.countDown();
            resetThread.join(5000);
        }

        assertFalse(resetThread.isAlive());
    }

    private void assertExecutorConfiguration(
            SimulationExecutorConfiguration configuration
    ) {
        assertNotNull(configuration);

        assertEquals(5, configuration.corePoolSize());
        assertEquals(5, configuration.maxPoolSize());
        assertEquals(100, configuration.queueCapacity());
        assertEquals(60L, configuration.keepAliveSeconds());
        assertEquals(100, configuration.maxInFlight());
    }

    private void executeQueuedTask() {

        assertEquals(1, queuedTasks.size());

        queuedTasks.removeFirst().run();
    }

    private SimulationReport createReport() {

        Instant now = Instant.now();

        return new SimulationReport(
                now,
                now,
                100,
                90,
                5,
                2,
                1,
                2,
                5000,
                20.0,
                50.0,
                10.0,
                100.0,
                90.0,
                95.0
        );
    }
}