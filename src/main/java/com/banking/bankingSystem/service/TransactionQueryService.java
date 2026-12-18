package com.banking.bankingSystem.service;

import com.banking.bankingSystem.dto.response.TransactionResponse;

import java.util.List;

public interface TransactionQueryService {

    List<TransactionResponse> getAccountTransactionHistory(Long accountId);

    TransactionResponse getTransactionByTransactionId(String transactionId);
}