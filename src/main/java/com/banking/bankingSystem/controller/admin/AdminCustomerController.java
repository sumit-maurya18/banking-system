package com.banking.bankingSystem.controller.admin;

import com.banking.bankingSystem.dto.request.CreateCustomerRequest;
import com.banking.bankingSystem.dto.response.CreatedCustomerResponse;
import com.banking.bankingSystem.service.CustomerManagementService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/customers")
public class AdminCustomerController {

    private final CustomerManagementService customerManagementService;

    public AdminCustomerController(
            CustomerManagementService customerManagementService) {
        this.customerManagementService = customerManagementService;
    }

    @PostMapping
    public ResponseEntity<CreatedCustomerResponse> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {

        CreatedCustomerResponse response =
                customerManagementService.createCustomer(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}