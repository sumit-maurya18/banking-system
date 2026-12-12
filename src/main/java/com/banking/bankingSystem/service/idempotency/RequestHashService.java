package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.enums.TransactionType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class RequestHashService {

    public String hashDeposit(Long accountId, BigDecimal amount) {
        return generateHash(
                TransactionType.DEPOSIT,
                accountId,
                null,
                amount
        );
    }

    public String hashWithdrawal(Long accountId, BigDecimal amount) {
        return generateHash(
                TransactionType.WITHDRAWAL,
                accountId,
                null,
                amount
        );
    }

    public String hashTransfer(
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {
        return generateHash(
                TransactionType.TRANSFER,
                sourceAccountId,
                destinationAccountId,
                amount
        );
    }

    private String generateHash(
            TransactionType transactionType,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {

        String normalizedAmount = amount == null
                ? null
                : amount.stripTrailingZeros().toPlainString();

        StringBuilder canonicalRequest = new StringBuilder();

        appendField(canonicalRequest, transactionType.name());
        appendField(
                canonicalRequest,
                sourceAccountId == null ? null : sourceAccountId.toString()
        );
        appendField(
                canonicalRequest,
                destinationAccountId == null
                        ? null
                        : destinationAccountId.toString()
        );
        appendField(canonicalRequest, normalizedAmount);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    canonicalRequest.toString()
                            .getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hashBytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable.",
                    exception
            );
        }
    }

    private void appendField(StringBuilder builder, String value) {

        if (value == null) {
            builder.append("-1:");
        } else {
            builder.append(value.length())
                    .append(':')
                    .append(value);
        }
    }
}