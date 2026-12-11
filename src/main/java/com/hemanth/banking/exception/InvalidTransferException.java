package com.hemanth.banking.exception;

import org.springframework.http.HttpStatus;

/** Thrown for transfers that break a rule: same account, over the daily limit, and so on. */
public class InvalidTransferException extends BankingException {

    public InvalidTransferException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}
