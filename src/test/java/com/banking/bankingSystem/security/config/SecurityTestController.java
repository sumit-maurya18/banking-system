package com.banking.bankingSystem.security.config;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SecurityTestController {

    @GetMapping("/api/v1/test/customer")
    public String customerEndpoint() {
        return "Customer access granted";
    }

    @GetMapping("/api/v1/admin/test")
    public String adminEndpoint() {
        return "Admin access granted";
    }

    @PostMapping("/api/v1/test/customer")
    public String customerPostEndpoint() {
        return "POST accepted";
    }
}