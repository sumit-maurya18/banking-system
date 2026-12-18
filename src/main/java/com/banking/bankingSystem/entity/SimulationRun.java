package com.banking.bankingSystem.entity;

import com.banking.bankingSystem.service.simulator.model.SimulationReport;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "simulation_runs")
public class SimulationRun {

    @Id
    @Column(name = "run_id", length = 36, nullable = false)
    private String runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private SimulationRunStatus status;

    @Column(name = "requested_transactions", nullable = false)
    private int requestedTransactions;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "total_transactions")
    private Long totalTransactions;

    @Column(name = "successful_transactions")
    private Long successfulTransactions;

    @Column(name = "business_rejected_transactions")
    private Long businessRejectedTransactions;

    @Column(name = "processing_failed_transactions")
    private Long processingFailedTransactions;

    @Column(name = "executor_rejected_transactions")
    private Long executorRejectedTransactions;

    @Column(name = "exceptional_transactions")
    private Long exceptionalTransactions;

    @Column(name = "total_duration_millis")
    private Long totalDurationMillis;

    @Column(name = "transactions_per_second")
    private Double transactionsPerSecond;

    @Column(name = "average_latency_millis")
    private Double averageLatencyMillis;

    @Column(name = "minimum_latency_millis")
    private Double minimumLatencyMillis;

    @Column(name = "maximum_latency_millis")
    private Double maximumLatencyMillis;

    @Column(name = "p95_latency_millis")
    private Double p95LatencyMillis;

    @Column(name = "p99_latency_millis")
    private Double p99LatencyMillis;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SimulationRun() {
    }

    public static SimulationRun fromSnapshot(SimulationRunSnapshot snapshot) {
        SimulationRun run = new SimulationRun();
        run.updateFromSnapshot(snapshot);
        return run;
    }

    public void updateFromSnapshot(SimulationRunSnapshot snapshot) {
        this.runId = snapshot.runId();
        this.status = snapshot.status();
        this.requestedTransactions = snapshot.requestedTransactions();
        this.startedAt = snapshot.startedAt();
        this.completedAt = snapshot.completedAt();
        this.errorMessage = snapshot.errorMessage();

        SimulationReport report = snapshot.report();

        if (report == null) {
            clearReportMetrics();
            return;
        }

        this.totalTransactions = report.totalTransactions();
        this.successfulTransactions = report.successfulTransactions();
        this.businessRejectedTransactions = report.businessRejectedTransactions();
        this.processingFailedTransactions = report.processingFailedTransactions();
        this.executorRejectedTransactions = report.executorRejectedTransactions();
        this.exceptionalTransactions = report.exceptionalTransactions();
        this.totalDurationMillis = report.totalDurationMillis();
        this.transactionsPerSecond = report.transactionsPerSecond();
        this.averageLatencyMillis = report.averageLatencyMillis();
        this.minimumLatencyMillis = report.minimumLatencyMillis();
        this.maximumLatencyMillis = report.maximumLatencyMillis();
        this.p95LatencyMillis = report.p95LatencyMillis();
        this.p99LatencyMillis = report.p99LatencyMillis();
    }

    private void clearReportMetrics() {
        this.totalTransactions = null;
        this.successfulTransactions = null;
        this.businessRejectedTransactions = null;
        this.processingFailedTransactions = null;
        this.executorRejectedTransactions = null;
        this.exceptionalTransactions = null;
        this.totalDurationMillis = null;
        this.transactionsPerSecond = null;
        this.averageLatencyMillis = null;
        this.minimumLatencyMillis = null;
        this.maximumLatencyMillis = null;
        this.p95LatencyMillis = null;
        this.p99LatencyMillis = null;
    }

    public SimulationRunSnapshot toSnapshot() {
        SimulationReport report = null;

        if (totalTransactions != null) {
            report = new SimulationReport(
                    startedAt,
                    completedAt,
                    totalTransactions,
                    successfulTransactions,
                    businessRejectedTransactions,
                    processingFailedTransactions,
                    executorRejectedTransactions,
                    exceptionalTransactions,
                    totalDurationMillis,
                    transactionsPerSecond,
                    averageLatencyMillis,
                    minimumLatencyMillis,
                    maximumLatencyMillis,
                    p95LatencyMillis,
                    p99LatencyMillis
            );
        }

        return new SimulationRunSnapshot(
                runId,
                status,
                requestedTransactions,
                startedAt,
                completedAt,
                report,
                errorMessage
        );
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public String getRunId() {
        return runId;
    }

    public SimulationRunStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}