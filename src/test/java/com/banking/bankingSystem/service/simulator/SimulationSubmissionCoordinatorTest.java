package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SimulationSubmissionCoordinatorTest {

    private TransactionSubmissionService submissionService;
    private SimulatorProperties properties;
    private SimulationSubmissionCoordinator coordinator;

    @BeforeEach
    void setUp() {
        submissionService = mock(TransactionSubmissionService.class);
        properties = new SimulatorProperties();
        properties.setMaxInFlight(2);

        coordinator = new SimulationSubmissionCoordinator(
                submissionService,
                properties
        );
    }

    @Test
    void submitAll_shouldCollectAllResults() {

        List<SimulatedTransactionRequest> requests = List.of(
                request("key-1"),
                request("key-2"),
                request("key-3")
        );

        when(submissionService.submit(any()))
                .thenAnswer(invocation -> {
                    SimulatedTransactionRequest request =
                            invocation.getArgument(0);

                    return CompletableFuture.completedFuture(result(
                            request.idempotencyKey()
                    ));
                });

        List<TransactionExecutionResult> results =
                coordinator.submitAll(requests);

        assertEquals(3, results.size());
        assertEquals("key-1", results.get(0).idempotencyKey());
        assertEquals("key-2", results.get(1).idempotencyKey());
        assertEquals("key-3", results.get(2).idempotencyKey());

        verify(submissionService, times(3)).submit(any());
    }

    @Test
    void submitAll_shouldReturnEmptyListForEmptyInput() {

        List<TransactionExecutionResult> results =
                coordinator.submitAll(List.of());

        assertNotNull(results);
        assertTrue(results.isEmpty());

        verifyNoInteractions(submissionService);
    }

    @Test
    void submitAll_shouldRejectNullInput() {

        assertThrows(
                IllegalArgumentException.class,
                () -> coordinator.submitAll(null)
        );

        verifyNoInteractions(submissionService);
    }

    @Test
    void submitAll_shouldRejectNonPositiveBatchSize() {

        properties.setMaxInFlight(0);

        assertThrows(
                IllegalArgumentException.class,
                () -> coordinator.submitAll(List.of(request("key-1")))
        );

        verifyNoInteractions(submissionService);
    }

    @Test
    void submitAll_shouldWaitForPreviousBatchBeforeSubmittingNext() {

        List<SimulatedTransactionRequest> requests = List.of(
                request("key-1"),
                request("key-2"),
                request("key-3")
        );

        List<CompletableFuture<TransactionExecutionResult>> futures =
                new ArrayList<>();

        when(submissionService.submit(any()))
                .thenAnswer(invocation -> {
                    SimulatedTransactionRequest request =
                            invocation.getArgument(0);

                    CompletableFuture<TransactionExecutionResult> future =
                            new CompletableFuture<>();

                    futures.add(future);

                    return future;
                });

        Thread submissionThread = new Thread(
                () -> coordinator.submitAll(requests)
        );

        submissionThread.start();

        try {
            long deadline = System.currentTimeMillis() + 3000;

            while (futures.size() < 2
                    && System.currentTimeMillis() < deadline) {
                Thread.sleep(10);
            }

            assertEquals(2, futures.size());
            verify(submissionService, times(2)).submit(any());

            futures.get(0).complete(result("key-1"));
            futures.get(1).complete(result("key-2"));

            deadline = System.currentTimeMillis() + 3000;

            while (futures.size() < 3
                    && System.currentTimeMillis() < deadline) {
                Thread.sleep(10);
            }

            assertEquals(3, futures.size());

            futures.get(2).complete(result("key-3"));

            submissionThread.join(3000);

            assertFalse(submissionThread.isAlive());

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            fail("Test interrupted.");
        }
    }

    private SimulatedTransactionRequest request(String key) {
        return new SimulatedTransactionRequest(
                key,
                TransactionType.DEPOSIT,
                null,
                1L,
                new BigDecimal("500.00")
        );
    }

    private TransactionExecutionResult result(String key) {
        return new TransactionExecutionResult(
                key,
                TransactionType.DEPOSIT,
                SimulationOutcome.SUCCESS,
                "TX-" + key,
                com.banking.bankingSystem.enums.TransactionStatus.SUCCESS,
                1000L,
                null,
                null,
                Instant.now()
        );
    }
}