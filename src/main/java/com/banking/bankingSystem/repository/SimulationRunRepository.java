package com.banking.bankingSystem.repository;

import com.banking.bankingSystem.entity.SimulationRun;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SimulationRunRepository
        extends JpaRepository<SimulationRun, String> {

    List<SimulationRun> findByStatus(SimulationRunStatus status);

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
            DELETE FROM SimulationRun s
            WHERE s.status IN :statuses
              AND s.completedAt IS NOT NULL
              AND s.completedAt < :cutoff
            """)
    int deleteExpiredRuns(
            @Param("statuses") List<SimulationRunStatus> statuses,
            @Param("cutoff") Instant cutoff
    );

    @Modifying(
            clearAutomatically = true,
            flushAutomatically = true
    )
    @Query("""
        UPDATE SimulationRun s
        SET s.status = :failedStatus,
            s.completedAt = :recoveryTime,
            s.errorMessage = :errorMessage
        WHERE s.status IN :interruptedStatuses
        """)
    int markInterruptedRunsAsFailed(
            @Param("interruptedStatuses")
            List<SimulationRunStatus> interruptedStatuses,

            @Param("failedStatus")
            SimulationRunStatus failedStatus,

            @Param("recoveryTime")
            Instant recoveryTime,

            @Param("errorMessage")
            String errorMessage
    );
}