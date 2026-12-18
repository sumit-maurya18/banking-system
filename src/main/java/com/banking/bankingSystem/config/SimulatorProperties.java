package com.banking.bankingSystem.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "banking.simulator")
public class SimulatorProperties {

    private boolean enabled = false;

    private int totalTransactions = 50000;

    private int maxInFlight = 500;

    private int fixtureAccountCount = 100;

    private BigDecimal initialBalance = new BigDecimal("100000.00");

    private int retentionDays = 30;

    private String cleanupCron = "0 0 2 * * *";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getTotalTransactions() {
        return totalTransactions;
    }

    public void setTotalTransactions(int totalTransactions) {
        this.totalTransactions = totalTransactions;
    }

    public int getMaxInFlight() {
        return maxInFlight;
    }

    public void setMaxInFlight(int maxInFlight) {
        this.maxInFlight = maxInFlight;
    }

    public int getFixtureAccountCount() {
        return fixtureAccountCount;
    }

    public void setFixtureAccountCount(int fixtureAccountCount) {
        this.fixtureAccountCount = fixtureAccountCount;
    }

    public BigDecimal getInitialBalance() {
        return initialBalance;
    }

    public void setInitialBalance(BigDecimal initialBalance) {
        this.initialBalance = initialBalance;
    }

    public int getRetentionDays() {
        return retentionDays;
    }

    public void setRetentionDays(int retentionDays) {
        this.retentionDays = retentionDays;
    }

    public String getCleanupCron() {
        return cleanupCron;
    }

    public void setCleanupCron(String cleanupCron) {
        this.cleanupCron = cleanupCron;
    }
}