package com.banking.bankingSystem.controller;

import com.banking.bankingSystem.dto.request.SimulationRunRequest;
import com.banking.bankingSystem.service.simulator.SimulationRunManager;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/simulator")
public class SimulationAdminController {

    private final SimulationRunManager simulationRunManager;

    public SimulationAdminController(
            SimulationRunManager simulationRunManager) {
        this.simulationRunManager = simulationRunManager;
    }

    /**
     * Starts an asynchronous transaction simulation
     * using the submitted run-specific configuration.
     */
    @PostMapping("/run")
    public ResponseEntity<SimulationRunSnapshot> startSimulation(
            @Valid @RequestBody SimulationRunRequest request) {

        try {
            SimulationRunSnapshot snapshot =
                    simulationRunManager.startRun(
                            request.toConfiguration()
                    );

            if (snapshot.status() == SimulationRunStatus.FAILED) {
                return ResponseEntity
                        .status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(snapshot);
            }

            return ResponseEntity.accepted().body(snapshot);

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage()
            );

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }

    /**
     * Retrieves the status and report of a simulation run.
     */
    @GetMapping("/run/{runId}")
    public ResponseEntity<SimulationRunSnapshot> getSimulationStatus(
            @PathVariable String runId) {

        SimulationRunSnapshot snapshot = simulationRunManager
                .getRun(runId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Simulation run not found: " + runId
                ));

        return ResponseEntity.ok(snapshot);
    }

    /**
     * Explicitly resets simulator fixture account balances.
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> resetSimulatorFixtures() {

        try {
            int resetCount = simulationRunManager.resetFixtures();

            return ResponseEntity.ok(Map.of(
                    "message", "Simulator fixtures reset successfully.",
                    "resetAccounts", resetCount
            ));

        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    exception.getMessage()
            );

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        }
    }
}