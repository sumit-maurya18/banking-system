package com.banking.bankingSystem.security.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.banking.bankingSystem.security.handler.LoginSuccessHandler;
import com.banking.bankingSystem.security.handler.LoginFailureHandler;
import com.banking.bankingSystem.security.handler.LogoutSuccessHandler;

import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityTestController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @MockitoBean
    private LoginSuccessHandler loginSuccessHandler;

    @MockitoBean
    private LoginFailureHandler loginFailureHandler;

    @MockitoBean
    private LogoutSuccessHandler logoutSuccessHandler;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedApiRequest_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/test/customer"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerAccessingCustomerApi_shouldReturn200() throws Exception {
        mockMvc.perform(get("/api/v1/test/customer"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerAccessingAdminApi_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/test"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void postWithoutCsrfToken_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/test/customer"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void postWithCsrfToken_shouldReachController() throws Exception {
        mockMvc.perform(post("/api/v1/test/customer").with(csrf()))
                .andExpect(status().isOk());
    }
}