
package com.banking.bankingSystem.repository;

import com.banking.bankingSystem.entity.SimulationRun;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class SimulationRunRepositoryTest {

    @Autowired
    private SimulationRunRepository simulationRunRepository;

    @Autowired
    private EntityManager entityManager;

    private SimulationExecutorConfiguration createExecutorConfiguration() {
        return new SimulationExecutorConfiguration(
                5,
                5,
                100,
                60L,
                100
        );
    }

    private void assertExecutorConfiguration(
            SimulationExecutorConfiguration actual
    ) {
        assertNotNull(actual);

        assertEquals(5, actual.corePoolSize());
        assertEquals(5, actual.maxPoolSize());
        assertEquals(100, actual.queueCapacity());
        assertEquals(60L, actual.keepAliveSeconds());
        assertEquals(100, actual.maxInFlight());
    }

    @Test
    void shouldPersistAndRetrieveQueuedSimulationRun() {

        String runId = UUID.randomUUID().toString();

        SimulationExecutorConfiguration configuration =
                createExecutorConfiguration();

        SimulationRunSnapshot snapshot = new SimulationRunSnapshot(
                runId,
                SimulationRunStatus.QUEUED,
                50000,
                null,
                null,
                null,
                null,
                configuration
        );

        SimulationRun savedRun =
                simulationRunRepository.saveAndFlush(
                        SimulationRun.fromSnapshot(snapshot)
                );

        assertEquals(runId, savedRun.getRunId());

        entityManager.clear();

        Optional<SimulationRun> result =
                simulationRunRepository.findById(runId);

        assertTrue(result.isPresent());

        SimulationRun retrievedRun = result.orElseThrow();

        assertEquals(runId, retrievedRun.getRunId());

        assertEquals(
                SimulationRunStatus.QUEUED,
                retrievedRun.getStatus()
        );

        SimulationRunSnapshot retrievedSnapshot =
                retrievedRun.toSnapshot();

        assertEquals(
                50000,
                retrievedSnapshot.requestedTransactions()
        );

        assertExecutorConfiguration(
                retrievedSnapshot.executorConfiguration()
        );

        assertNotNull(retrievedRun.getCreatedAt());
    }

    @Test
    void shouldPersistCompletedRunWithAllReportMetrics() {

        String runId = UUID.randomUUID().toString();

        Instant startedAt = Instant.now().minusSeconds(10);
        Instant completedAt = Instant.now();

        SimulationReport report = new SimulationReport(
                startedAt,
                completedAt,
                50000,
                45000,
                2000,
                1000,
                1000,
                1000,
                10000,
                5000.0,
                2.5,
                0.5,
                25.0,
                10.0,
                20.0
        );

        SimulationExecutorConfiguration configuration =
                createExecutorConfiguration();

        SimulationRunSnapshot snapshot = new SimulationRunSnapshot(
                runId,
                SimulationRunStatus.COMPLETED,
                50000,
                startedAt,
                completedAt,
                report,
                null,
                configuration
        );

        simulationRunRepository.saveAndFlush(
                SimulationRun.fromSnapshot(snapshot)
        );

        entityManager.clear();

        SimulationRun retrievedRun =
                simulationRunRepository.findById(runId)
                        .orElseThrow();

        SimulationRunSnapshot retrievedSnapshot =
                retrievedRun.toSnapshot();

        assertEquals(
                SimulationRunStatus.COMPLETED,
                retrievedSnapshot.status()
        );

        assertNotNull(retrievedSnapshot.report());

        assertExecutorConfiguration(
                retrievedSnapshot.executorConfiguration()
        );

        SimulationReport retrievedReport =
                retrievedSnapshot.report();

        assertEquals(50000L, retrievedReport.totalTransactions());
        assertEquals(45000L, retrievedReport.successfulTransactions());
        assertEquals(2000L, retrievedReport.businessRejectedTransactions());
        assertEquals(1000L, retrievedReport.processingFailedTransactions());
        assertEquals(1000L, retrievedReport.executorRejectedTransactions());
        assertEquals(1000L, retrievedReport.exceptionalTransactions());

        assertEquals(5000.0, retrievedReport.transactionsPerSecond());
        assertEquals(2.5, retrievedReport.averageLatencyMillis());
        assertEquals(0.5, retrievedReport.minimumLatencyMillis());
        assertEquals(25.0, retrievedReport.maximumLatencyMillis());
        assertEquals(10.0, retrievedReport.p95LatencyMillis());
        assertEquals(20.0, retrievedReport.p99LatencyMillis());
    }

    @Test
    void shouldUpdateQueuedRunToCompleted() {

        String runId = UUID.randomUUID().toString();

        SimulationExecutorConfiguration configuration =
                createExecutorConfiguration();

        SimulationRun queuedRun = SimulationRun.fromSnapshot(
                new SimulationRunSnapshot(
                        runId,
                        SimulationRunStatus.QUEUED,
                        1000,
                        null,
                        null,
                        null,
                        null,
                        configuration
                )
        );

        simulationRunRepository.saveAndFlush(queuedRun);

        Instant startedAt = Instant.now();
        Instant completedAt = Instant.now();

        SimulationReport report = new SimulationReport(
                startedAt,
                completedAt,
                1000,
                950,
                20,
                10,
                10,
                10,
                2000,
                500.0,
                2.0,
                0.5,
                8.0,
                5.0,
                7.0
        );

        queuedRun.updateFromSnapshot(
                new SimulationRunSnapshot(
                        runId,
                        SimulationRunStatus.COMPLETED,
                        1000,
                        startedAt,
                        completedAt,
                        report,
                        null,
                        configuration
                )
        );

        simulationRunRepository.saveAndFlush(queuedRun);

        entityManager.clear();

        SimulationRun updatedRun =
                simulationRunRepository.findById(runId)
                        .orElseThrow();

        assertEquals(
                SimulationRunStatus.COMPLETED,
                updatedRun.getStatus()
        );

        SimulationRunSnapshot updatedSnapshot =
                updatedRun.toSnapshot();

        assertEquals(
                1000L,
                updatedSnapshot.report().totalTransactions()
        );

        assertExecutorConfiguration(
                updatedSnapshot.executorConfiguration()
        );
    }

    @Test
    void shouldReturnEmptyWhenSimulationRunDoesNotExist() {

        Optional<SimulationRun> result =
                simulationRunRepository.findById(
                        UUID.randomUUID().toString()
                );

        assertTrue(result.isEmpty());
    }
}
