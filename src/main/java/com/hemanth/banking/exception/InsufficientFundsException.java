package com.hemanth.banking.exception;

import org.springframework.http.HttpStatus;

public class InsufficientFundsException extends BankingException {

    public InsufficientFundsException(String accountNumber) {
        super("Insufficient balance in account " + accountNumber, HttpStatus.UNPROCESSABLE_ENTITY);
    }
}
