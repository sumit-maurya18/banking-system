package com.banking.bankingSystem.security.handler;

import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.SecurityAuditService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log =
            LoggerFactory.getLogger(LoginSuccessHandler.class);

    private final SecurityAuditService securityAuditService;

    public LoginSuccessHandler(SecurityAuditService securityAuditService) {
        this.securityAuditService = securityAuditService;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        try {
            if (authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
                securityAuditService.recordLoginSuccess(
                        userDetails,
                        request.getRemoteAddr()
                );
            } else {
                log.warn("Login succeeded with an unexpected principal type.");
            }
        } catch (RuntimeException exception) {
            log.error("Failed to persist successful login audit event.", exception);
        }

        response.sendRedirect("/");
    }
}