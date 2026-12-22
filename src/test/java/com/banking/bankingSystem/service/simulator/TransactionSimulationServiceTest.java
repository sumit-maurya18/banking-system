package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationRunConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationExecutorConfiguration;

import java.math.BigDecimal;
import java.util.concurrent.ThreadPoolExecutor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransactionSimulationServiceTest {

    private SimulatorProperties properties;
    private SimulatorFixtureService fixtureService;
    private TransactionWorkloadGenerator workloadGenerator;
    private SimulationSubmissionCoordinator submissionCoordinator;
    private SimulationReportService reportService;

    private TransactionSimulationService simulationService;

    @BeforeEach
    void setUp() {
        properties = new SimulatorProperties();
        properties.setEnabled(true);
        properties.setTotalTransactions(100);

        fixtureService = mock(SimulatorFixtureService.class);
        workloadGenerator = mock(TransactionWorkloadGenerator.class);
        submissionCoordinator = mock(SimulationSubmissionCoordinator.class);
        reportService = mock(SimulationReportService.class);

        simulationService = new TransactionSimulationService(
                properties,
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );
    }

    @Test
    void runSimulation_shouldExecuteCompletePipeline() {

        List<Long> accountIds = List.of(1L, 2L);

        List<SimulatedTransactionRequest> requests = List.of();
        List<TransactionExecutionResult> results = List.of();

        SimulationReport expectedReport = mock(SimulationReport.class);

        when(fixtureService.prepareFixtures())
                .thenReturn(accountIds);

        when(workloadGenerator.generate(100, accountIds))
                .thenReturn(requests);

        when(submissionCoordinator.submitAll(requests))
                .thenReturn(results);

        when(reportService.generateReport(
                eq(results),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(expectedReport);

        SimulationReport actualReport =
                simulationService.runSimulation();

        assertSame(expectedReport, actualReport);

        InOrder inOrder = inOrder(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );

        inOrder.verify(fixtureService).prepareFixtures();
        inOrder.verify(workloadGenerator).generate(100, accountIds);
        inOrder.verify(submissionCoordinator).submitAll(requests);
        inOrder.verify(reportService).generateReport(
                eq(results),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void runSimulation_shouldRejectWhenSimulatorDisabled() {

        properties.setEnabled(false);

        assertThrows(
                IllegalStateException.class,
                () -> simulationService.runSimulation()
        );

        verifyNoInteractions(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );
    }

    @Test
    void runSimulation_shouldRejectNonPositiveTransactionCount() {

        properties.setTotalTransactions(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> simulationService.runSimulation()
        );

        verifyNoInteractions(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );
    }


    @Test
    void runSimulationWithConfiguration_shouldExecuteConfiguredPipeline() {

        List<Long> accountIds = List.of(1L, 2L);
        List<SimulatedTransactionRequest> requests = List.of();
        List<TransactionExecutionResult> results = List.of();

        SimulationExecutorConfiguration executorConfiguration =
                new SimulationExecutorConfiguration(
                        2, 2, 100, 60, 50
                );

        SimulationRunConfiguration configuration =
                new SimulationRunConfiguration(
                        200,
                        10,
                        new BigDecimal("50000.00"),
                        executorConfiguration
                );

        ThreadPoolExecutor executor = mock(ThreadPoolExecutor.class);

        SimulationReport expectedReport = mock(SimulationReport.class);

        when(fixtureService.prepareFixtures(
                10,
                new BigDecimal("50000.00")
        )).thenReturn(accountIds);

        when(workloadGenerator.generate(200, accountIds))
                .thenReturn(requests);

        when(submissionCoordinator.submitAll(
                requests,
                50,
                executor
        )).thenReturn(results);

        when(reportService.generateReport(
                eq(results),
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(expectedReport);

        SimulationReport actualReport =
                simulationService.runSimulation(configuration, executor);

        assertSame(expectedReport, actualReport);

        InOrder inOrder = inOrder(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );

        inOrder.verify(fixtureService).prepareFixtures(
                10,
                new BigDecimal("50000.00")
        );

        inOrder.verify(workloadGenerator).generate(200, accountIds);

        inOrder.verify(submissionCoordinator).submitAll(
                requests,
                50,
                executor
        );

        inOrder.verify(reportService).generateReport(
                eq(results),
                any(Instant.class),
                any(Instant.class)
        );
    }

    @Test
    void runSimulationWithConfiguration_shouldRejectNullConfiguration() {

        ThreadPoolExecutor executor = mock(ThreadPoolExecutor.class);

        assertThrows(
                NullPointerException.class,
                () -> simulationService.runSimulation(null, executor)
        );

        verifyNoInteractions(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );
    }

    @Test
    void runSimulationWithConfiguration_shouldRejectNullExecutor() {

        SimulationExecutorConfiguration executorConfiguration =
                new SimulationExecutorConfiguration(
                        2, 2, 100, 60, 50
                );

        SimulationRunConfiguration configuration =
                new SimulationRunConfiguration(
                        200,
                        10,
                        new BigDecimal("50000.00"),
                        executorConfiguration
                );

        assertThrows(
                NullPointerException.class,
                () -> simulationService.runSimulation(configuration, null)
        );

        verifyNoInteractions(
                fixtureService,
                workloadGenerator,
                submissionCoordinator,
                reportService
        );
    }

}