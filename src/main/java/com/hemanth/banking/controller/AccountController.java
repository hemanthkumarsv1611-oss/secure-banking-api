package com.hemanth.banking.controller;

import com.hemanth.banking.dto.AccountResponse;
import com.hemanth.banking.dto.AmountRequest;
import com.hemanth.banking.dto.TransactionResponse;
import com.hemanth.banking.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Endpoints for the logged-in customer's own accounts. The user comes from the JWT. */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse openAccount(@AuthenticationPrincipal UserDetails user) {
        return accountService.openAccount(user.getUsername());
    }

    @GetMapping
    public List<AccountResponse> myAccounts(@AuthenticationPrincipal UserDetails user) {
        return accountService.getMyAccounts(user.getUsername());
    }

    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(@PathVariable String accountNumber,
                                      @AuthenticationPrincipal UserDetails user) {
        return accountService.getAccount(accountNumber, user.getUsername());
    }

    @PostMapping("/{accountNumber}/deposit")
    public AccountResponse deposit(@PathVariable String accountNumber, @Valid @RequestBody AmountRequest request,
                                   @AuthenticationPrincipal UserDetails user) {
        return accountService.deposit(accountNumber, request.amount(), request.description(), user.getUsername());
    }

    @PostMapping("/{accountNumber}/withdraw")
    public AccountResponse withdraw(@PathVariable String accountNumber, @Valid @RequestBody AmountRequest request,
                                    @AuthenticationPrincipal UserDetails user) {
        return accountService.withdraw(accountNumber, request.amount(), request.description(), user.getUsername());
    }

    /** Paged statement, newest first: /api/accounts/HB.../transactions?page=0&size=10 */
    @GetMapping("/{accountNumber}/transactions")
    public Page<TransactionResponse> statement(@PathVariable String accountNumber,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size,
                                               @AuthenticationPrincipal UserDetails user) {
        return accountService.getStatement(accountNumber, user.getUsername(), page, size);
    }
}
