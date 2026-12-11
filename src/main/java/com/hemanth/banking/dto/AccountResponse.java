package com.hemanth.banking.dto;

import com.hemanth.banking.entity.Account;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** What the API returns for an account. Entities are never sent to the client directly. */
public record AccountResponse(String accountNumber, String ownerName, BigDecimal balance, LocalDateTime createdAt) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getAccountNumber(), account.getOwner().getFullName(),
                account.getBalance(), account.getCreatedAt());
    }
}
