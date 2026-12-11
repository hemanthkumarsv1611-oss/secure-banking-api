package com.hemanth.banking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Secure Banking API.
 *
 * A simplified version of what a core-banking backend does: customers open accounts,
 * move money between them, and every action is recorded in an audit trail.
 */
@SpringBootApplication
public class BankingApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankingApplication.class, args);
    }
}
