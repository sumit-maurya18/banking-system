package com.banking.bankingSystem.controller;

import com.banking.bankingSystem.security.config.SecurityConfig;
import com.banking.bankingSystem.security.handler.LoginSuccessHandler;
import com.banking.bankingSystem.security.handler.LoginFailureHandler;
import com.banking.bankingSystem.security.handler.LogoutSuccessHandler;
import com.banking.bankingSystem.service.simulator.SimulationRunManager;
import com.banking.bankingSystem.service.simulator.model.SimulationRunConfiguration;
import com.banking.bankingSystem.service.simulator.model.SimulationRunSnapshot;
import com.banking.bankingSystem.service.simulator.model.SimulationRunStatus;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SimulationAdminController.class)
@Import(SecurityConfig.class)
class SimulationAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LoginSuccessHandler loginSuccessHandler;

    @MockitoBean
    private LoginFailureHandler loginFailureHandler;

    @MockitoBean
    private LogoutSuccessHandler logoutSuccessHandler;

    @MockitoBean
    private SimulationRunManager simulationRunManager;

    private static final String BASE_URL =
            "/api/v1/admin/simulator";

    private static final String VALID_SIMULATION_REQUEST = """
            {
                "totalTransactions": 50000,
                "fixtureAccountCount": 100,
                "initialBalance": 100000.00,
                "workerCount": 5,
                "queueCapacity": 1000,
                "keepAliveSeconds": 60,
                "maxInFlight": 500
            }
            """;

    // ---------------------------------------------------------
    // Simulation start tests
    // ---------------------------------------------------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void startSimulation_asAdmin_shouldReturn202() throws Exception {

        SimulationRunSnapshot snapshot = new SimulationRunSnapshot(
                "run-123",
                SimulationRunStatus.QUEUED,
                50000,
                null,
                null,
                null,
                null,
                null
        );

        when(simulationRunManager.startRun(
                any(SimulationRunConfiguration.class)))
                .thenReturn(snapshot);

        mockMvc.perform(post(BASE_URL + "/run")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SIMULATION_REQUEST))
                .andExpect(status().isAccepted())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.runId").value("run-123"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.requestedTransactions").value(50000));

        verify(simulationRunManager).startRun(
                any(SimulationRunConfiguration.class));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void startSimulation_asCustomer_shouldReturn403() throws Exception {

        mockMvc.perform(post(BASE_URL + "/run")
                        .with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(simulationRunManager);
    }

    @Test
    void startSimulation_unauthenticated_shouldReturn401() throws Exception {

        mockMvc.perform(post(BASE_URL + "/run")
                        .with(csrf()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(simulationRunManager);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void startSimulation_whenDisabled_shouldReturn409() throws Exception {

        when(simulationRunManager.startRun(
                any(SimulationRunConfiguration.class)))
                .thenThrow(new IllegalStateException(
                        "Transaction simulator is disabled."));

        mockMvc.perform(post(BASE_URL + "/run")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SIMULATION_REQUEST))
                .andExpect(status().isConflict());

        verify(simulationRunManager).startRun(
                any(SimulationRunConfiguration.class));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void startSimulation_withoutCsrf_shouldReturn403() throws Exception {

        mockMvc.perform(post(BASE_URL + "/run"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(simulationRunManager);
    }

    // ---------------------------------------------------------
    // Simulation status tests
    // ---------------------------------------------------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void getSimulationStatus_asAdmin_shouldReturn200() throws Exception {

        SimulationRunSnapshot snapshot = new SimulationRunSnapshot(
                "run-123",
                SimulationRunStatus.COMPLETED,
                50000,
                null,
                null,
                null,
                null,
                null
        );

        when(simulationRunManager.getRun("run-123"))
                .thenReturn(Optional.of(snapshot));

        mockMvc.perform(get(BASE_URL + "/run/run-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.runId").value("run-123"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.requestedTransactions").value(50000));

        verify(simulationRunManager).getRun("run-123");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getSimulationStatus_unknownRun_shouldReturn404() throws Exception {

        when(simulationRunManager.getRun("unknown-run"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get(BASE_URL + "/run/unknown-run"))
                .andExpect(status().isNotFound());

        verify(simulationRunManager).getRun("unknown-run");
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void getSimulationStatus_asCustomer_shouldReturn403() throws Exception {

        mockMvc.perform(get(BASE_URL + "/run/run-123"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(simulationRunManager);
    }

    // ---------------------------------------------------------
    // Fixture reset tests
    // ---------------------------------------------------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void resetSimulatorFixtures_asAdmin_shouldReturn200() throws Exception {

        when(simulationRunManager.resetFixtures()).thenReturn(100);

        mockMvc.perform(post(BASE_URL + "/reset")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message")
                        .value("Simulator fixtures reset successfully."))
                .andExpect(jsonPath("$.resetAccounts").value(100));

        verify(simulationRunManager).resetFixtures();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void resetSimulatorFixtures_whenSimulationRunning_shouldReturn409()
            throws Exception {

        when(simulationRunManager.resetFixtures())
                .thenThrow(new IllegalStateException(
                        "Cannot reset simulator fixtures while another "
                                + "simulation or fixture operation is running."));

        mockMvc.perform(post(BASE_URL + "/reset")
                        .with(csrf()))
                .andExpect(status().isConflict());

        verify(simulationRunManager).resetFixtures();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void resetSimulatorFixtures_withInvalidConfiguration_shouldReturn400()
            throws Exception {

        when(simulationRunManager.resetFixtures())
                .thenThrow(new IllegalArgumentException(
                        "Simulator fixture account count must be positive."));

        mockMvc.perform(post(BASE_URL + "/reset")
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        verify(simulationRunManager).resetFixtures();
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void resetSimulatorFixtures_asCustomer_shouldReturn403()
            throws Exception {

        mockMvc.perform(post(BASE_URL + "/reset")
                        .with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(simulationRunManager);
    }

    @Test
    void resetSimulatorFixtures_unauthenticated_shouldReturn401()
            throws Exception {

        mockMvc.perform(post(BASE_URL + "/reset")
                        .with(csrf()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(simulationRunManager);
    }
}