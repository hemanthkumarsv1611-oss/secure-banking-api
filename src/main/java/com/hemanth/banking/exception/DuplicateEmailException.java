package com.hemanth.banking.exception;

import org.springframework.http.HttpStatus;

public class DuplicateEmailException extends BankingException {

    public DuplicateEmailException(String email) {
        super("An account with email " + email + " already exists", HttpStatus.CONFLICT);
    }
}
