package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
import com.banking.bankingSystem.repository.SimulationRunRepository;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SimulationRunRetentionServiceTest {

    @Mock
    private SimulationRunRepository simulationRunRepository;

    @Mock
    private SimulatorProperties simulatorProperties;

    @InjectMocks
    private SimulationRunRetentionService retentionService;

    @BeforeEach
    void setUp() {
        when(simulatorProperties.getRetentionDays()).thenReturn(30);
    }

    @Test
    void cleanupExpiredRunsAtStartup_shouldDeleteExpiredRuns() {

        when(simulationRunRepository.deleteExpiredRuns(
                any(),
                any()
        )).thenReturn(5);

        Instant beforeExecution = Instant.now();

        retentionService.cleanupExpiredRunsAtStartup();

        Instant afterExecution = Instant.now();

        ArgumentCaptor<List<SimulationRunStatus>> statusesCaptor =
                ArgumentCaptor.forClass(List.class);

        ArgumentCaptor<Instant> cutoffCaptor =
                ArgumentCaptor.forClass(Instant.class);

        verify(simulationRunRepository).deleteExpiredRuns(
                statusesCaptor.capture(),
                cutoffCaptor.capture()
        );

        assertEquals(
                List.of(
                        SimulationRunStatus.COMPLETED,
                        SimulationRunStatus.FAILED
                ),
                statusesCaptor.getValue()
        );

        Instant cutoff = cutoffCaptor.getValue();

        assertTrue(
                !cutoff.isBefore(beforeExecution.minus(30, ChronoUnit.DAYS))
                        && !cutoff.isAfter(
                        afterExecution.minus(30, ChronoUnit.DAYS)
                )
        );
    }

    @Test
    void cleanupExpiredRunsOnSchedule_shouldDeleteExpiredRuns() {

        when(simulationRunRepository.deleteExpiredRuns(
                any(),
                any()
        )).thenReturn(3);

        retentionService.cleanupExpiredRunsOnSchedule();

        verify(simulationRunRepository).deleteExpiredRuns(
                eq(List.of(
                        SimulationRunStatus.COMPLETED,
                        SimulationRunStatus.FAILED
                )),
                any(Instant.class)
        );
    }

    @Test
    void cleanupExpiredRuns_shouldRejectInvalidRetentionDays() {

        when(simulatorProperties.getRetentionDays()).thenReturn(0);

        assertThrows(
                IllegalStateException.class,
                retentionService::cleanupExpiredRunsAtStartup
        );
    }
}