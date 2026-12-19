package com.banking.bankingSystem.security.handler;

import com.banking.bankingSystem.service.SecurityAuditService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private static final Logger log =
            LoggerFactory.getLogger(LoginFailureHandler.class);

    private final SecurityAuditService securityAuditService;

    public LoginFailureHandler(SecurityAuditService securityAuditService) {
        this.securityAuditService = securityAuditService;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException, ServletException {

        String email = request.getParameter("username");

        try {
            securityAuditService.recordLoginFailure(
                    email,
                    request.getRemoteAddr()
            );
        } catch (RuntimeException auditException) {
            log.error("Failed to persist unsuccessful login audit event.",
                    auditException);
        }

        response.sendRedirect("/login?error");
    }
}