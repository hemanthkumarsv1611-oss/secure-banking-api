package com.hemanth.banking.dto;

import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(Long id, TransactionType type, BigDecimal amount, String fromAccount,
                                  String toAccount, String description, LocalDateTime createdAt) {

    public static TransactionResponse from(BankTransaction txn) {
        return new TransactionResponse(txn.getId(), txn.getType(), txn.getAmount(),
                txn.getSourceAccountNumber(), txn.getTargetAccountNumber(), txn.getDescription(),
                txn.getCreatedAt());
    }
}
