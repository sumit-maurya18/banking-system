package com.banking.bankingSystem.security.handler;

import com.banking.bankingSystem.security.authentication.CustomUserDetails;
import com.banking.bankingSystem.service.SecurityAuditService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class LogoutSuccessHandler
        implements org.springframework.security.web.authentication.logout.LogoutSuccessHandler {

    private static final Logger log =
            LoggerFactory.getLogger(LogoutSuccessHandler.class);

    private final SecurityAuditService securityAuditService;

    public LogoutSuccessHandler(SecurityAuditService securityAuditService) {
        this.securityAuditService = securityAuditService;
    }

    @Override
    public void onLogoutSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {

        try {
            if (authentication != null
                    && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {

                securityAuditService.recordLogout(
                        userDetails,
                        request.getRemoteAddr()
                );
            }
        } catch (RuntimeException exception) {
            log.error("Failed to persist logout audit event.", exception);
        }

        response.sendRedirect("/login?logout");
    }
}