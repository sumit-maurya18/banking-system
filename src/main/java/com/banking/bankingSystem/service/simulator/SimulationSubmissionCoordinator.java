package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
public class SimulationSubmissionCoordinator {

    private final TransactionSubmissionService transactionSubmissionService;
    private final SimulatorProperties simulatorProperties;

    public SimulationSubmissionCoordinator(
            TransactionSubmissionService transactionSubmissionService,
            SimulatorProperties simulatorProperties
    ) {
        this.transactionSubmissionService = transactionSubmissionService;
        this.simulatorProperties = simulatorProperties;
    }

    public List<TransactionExecutionResult> submitAll(
            List<SimulatedTransactionRequest> requests
    ) {

        if (requests == null) {
            throw new IllegalArgumentException(
                    "Transaction requests cannot be null."
            );
        }

        int maxInFlight = simulatorProperties.getMaxInFlight();

        if (maxInFlight <= 0) {
            throw new IllegalArgumentException(
                    "Maximum in-flight transactions must be positive."
            );
        }

        if (requests.isEmpty()) {
            return List.of();
        }

        TransactionExecutionResult[] results =
                new TransactionExecutionResult[requests.size()];

        List<PendingSubmission> inFlight = new ArrayList<>();

        int nextRequestIndex = 0;
        int completedCount = 0;

        RuntimeException firstFailure = null;

        while (completedCount < requests.size()) {

            // Fill the sliding window.
            while (nextRequestIndex < requests.size()
                    && inFlight.size() < maxInFlight) {

                int index = nextRequestIndex++;

                CompletableFuture<TransactionExecutionResult> future;

                try {
                    future = transactionSubmissionService.submit(
                            requests.get(index)
                    );

                    if (future == null) {
                        throw new IllegalStateException(
                                "Transaction submission returned a null future."
                        );
                    }

                } catch (RuntimeException exception) {

                    // Track synchronous submission failures as completed
                    // exceptionally, rather than abandoning in-flight work.
                    future = CompletableFuture.failedFuture(exception);
                }

                inFlight.add(new PendingSubmission(index, future));
            }

            // Wait for at least one future to complete.
            // Exceptional completion must not interrupt coordination.
            CompletableFuture.anyOf(
                    inFlight.stream()
                            .map(PendingSubmission::future)
                            .toArray(CompletableFuture[]::new)
            ).handle((ignored, exception) -> null).join();

            // Collect every completed future.
            var iterator = inFlight.iterator();

            while (iterator.hasNext()) {

                PendingSubmission pending = iterator.next();

                if (pending.future().isDone()) {

                    try {
                        results[pending.index()] =
                                pending.future().join();

                    } catch (RuntimeException exception) {

                        // Preserve the first failure and retain subsequent
                        // failures for diagnostics.
                        if (firstFailure == null) {
                            firstFailure = exception;
                        } else {
                            firstFailure.addSuppressed(exception);
                        }
                    }

                    iterator.remove();
                    completedCount++;
                }
            }
        }

        // All submitted work has now completed.
        // Only now propagate an exceptional simulation result.
        if (firstFailure != null) {
            throw new IllegalStateException(
                    "One or more transaction submissions failed exceptionally.",
                    firstFailure
            );
        }

        return List.of(results);
    }

    private record PendingSubmission(
            int index,
            CompletableFuture<TransactionExecutionResult> future
    ) {
    }
}