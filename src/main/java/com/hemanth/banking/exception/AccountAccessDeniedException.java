package com.hemanth.banking.exception;

import org.springframework.http.HttpStatus;

/** Thrown when a logged-in customer tries to use an account that belongs to someone else. */
public class AccountAccessDeniedException extends BankingException {

    public AccountAccessDeniedException(String accountNumber) {
        super("You do not own account " + accountNumber, HttpStatus.FORBIDDEN);
    }
}
