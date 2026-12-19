package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.SecurityEvent;
import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.SecurityEventOutcome;
import com.banking.bankingSystem.repository.SecurityEventRepository;
import com.banking.bankingSystem.repository.UserRepository;
import com.banking.bankingSystem.security.authentication.CustomUserDetails;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityAuditService {

    private final SecurityEventRepository securityEventRepository;
    private final UserRepository userRepository;

    public SecurityAuditService(
            SecurityEventRepository securityEventRepository,
            UserRepository userRepository) {
        this.securityEventRepository = securityEventRepository;
        this.userRepository = userRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginSuccess(
            CustomUserDetails userDetails,
            String ipAddress) {

        User user = userDetails.getDomainUser();

        saveEvent(
                user,
                getEventType(user, "LOGIN"),
                SecurityEventOutcome.SUCCESS,
                ipAddress,
                "User successfully authenticated."
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginFailure(String email, String ipAddress) {

        User user = (email == null || email.isBlank())
                ? null
                : userRepository.findByEmail(email).orElse(null);

        String eventType = user == null
                ? "LOGIN"
                : getEventType(user, "LOGIN");

        saveEvent(
                user,
                eventType,
                SecurityEventOutcome.FAILURE,
                ipAddress,
                "Authentication failed."
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogout(
            CustomUserDetails userDetails,
            String ipAddress) {

        User user = userDetails != null
                ? userDetails.getDomainUser()
                : null;

        saveEvent(
                user,
                getEventType(user, "LOGOUT"),
                SecurityEventOutcome.SUCCESS,
                ipAddress,
                "User successfully logged out."
        );
    }

    private String getEventType(User user, String action) {
        return action;
    }

    private void saveEvent(
            User user,
            String eventType,
            SecurityEventOutcome outcome,
            String ipAddress,
            String description) {

        SecurityEvent event = new SecurityEvent();
        event.setUser(user);
        event.setEventType(eventType);
        event.setOutcome(outcome);
        event.setIpAddress(ipAddress);
        event.setDescription(description);

        securityEventRepository.save(event);
    }
}