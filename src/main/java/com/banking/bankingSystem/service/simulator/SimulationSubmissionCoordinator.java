package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class SimulationSubmissionCoordinator {

    private final TransactionSubmissionService transactionSubmissionService;
    private final SimulatorProperties simulatorProperties;

    public SimulationSubmissionCoordinator(
            TransactionSubmissionService transactionSubmissionService,
            SimulatorProperties simulatorProperties) {

        this.transactionSubmissionService = transactionSubmissionService;
        this.simulatorProperties = simulatorProperties;
    }

    /**
     * Existing submission method.
     * Uses the configured max-in-flight value and shared executor.
     */
    public List<TransactionExecutionResult> submitAll(
            List<SimulatedTransactionRequest> requests) {

        return submitAll(
                requests,
                simulatorProperties.getMaxInFlight(),
                null);
    }

    /**
     * Submits using an explicitly configured in-flight limit
     * and the dedicated simulation executor.
     */
    public List<TransactionExecutionResult> submitAll(
            List<SimulatedTransactionRequest> requests,
            int maxInFlight,
            ThreadPoolExecutor executor) {

        if (requests == null) {
            throw new IllegalArgumentException(
                    "Transaction requests cannot be null.");
        }

        if (maxInFlight <= 0) {
            throw new IllegalArgumentException(
                    "Maximum in-flight transactions must be positive.");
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

            // Fill the bounded sliding submission window.
            while (nextRequestIndex < requests.size()
                    && inFlight.size() < maxInFlight) {

                int index = nextRequestIndex++;

                CompletableFuture<TransactionExecutionResult> future;

                try {
                    future = executor == null
                            ? transactionSubmissionService.submit(
                            requests.get(index))
                            : transactionSubmissionService.submit(
                            requests.get(index),
                            executor);

                    if (future == null) {
                        throw new IllegalStateException(
                                "Transaction submission returned a null future.");
                    }

                } catch (RuntimeException exception) {

                    // Track synchronous failures without abandoning
                    // transactions that are already in flight.
                    future = CompletableFuture.failedFuture(exception);
                }

                inFlight.add(new PendingSubmission(index, future));
            }

            // Wait until at least one submitted transaction completes.
            CompletableFuture.anyOf(
                    inFlight.stream()
                            .map(PendingSubmission::future)
                            .toArray(CompletableFuture[]::new)
            ).handle((ignored, exception) -> null).join();

            // Collect every completed transaction.
            var iterator = inFlight.iterator();

            while (iterator.hasNext()) {

                PendingSubmission pending = iterator.next();

                if (pending.future().isDone()) {

                    try {
                        results[pending.index()] =
                                pending.future().join();

                    } catch (RuntimeException exception) {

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

        // Propagate exceptional completion only after all submissions finish.
        if (firstFailure != null) {
            throw new IllegalStateException(
                    "One or more transaction submissions failed exceptionally.",
                    firstFailure);
        }

        return List.of(results);
    }

    private record PendingSubmission(
            int index,
            CompletableFuture<TransactionExecutionResult> future) {
    }
}