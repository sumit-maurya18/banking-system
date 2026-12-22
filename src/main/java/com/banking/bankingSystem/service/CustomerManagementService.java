package com.banking.bankingSystem.service;

import com.banking.bankingSystem.dto.request.CreateCustomerRequest;
import com.banking.bankingSystem.dto.response.CreatedCustomerResponse;

public interface CustomerManagementService {

    CreatedCustomerResponse createCustomer(CreateCustomerRequest request);
}