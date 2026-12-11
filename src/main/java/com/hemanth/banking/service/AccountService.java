package com.hemanth.banking.service;

import com.hemanth.banking.dto.AccountResponse;
import com.hemanth.banking.dto.TransactionResponse;
import com.hemanth.banking.entity.Account;
import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.TransactionType;
import com.hemanth.banking.entity.User;
import com.hemanth.banking.exception.AccountAccessDeniedException;
import com.hemanth.banking.exception.BankingException;
import com.hemanth.banking.exception.ResourceNotFoundException;
import com.hemanth.banking.repository.AccountRepository;
import com.hemanth.banking.repository.BankTransactionRepository;
import com.hemanth.banking.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;

@Service
public class AccountService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final BankTransactionRepository transactionRepository;
    private final AuditService auditService;

    public AccountService(AccountRepository accountRepository, UserRepository userRepository,
                          BankTransactionRepository transactionRepository, AuditService auditService) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public AccountResponse openAccount(String email) {
        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
        Account account = accountRepository.save(new Account(generateAccountNumber(), owner));
        auditService.recordSuccess(email, "OPEN_ACCOUNT", "Opened account " + account.getAccountNumber());
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getMyAccounts(String email) {
        return accountRepository.findByOwner_EmailOrderByCreatedAtAsc(email).stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(String accountNumber, String email) {
        Account account = findAccount(accountNumber);
        checkOwnership(account, email);
        return AccountResponse.from(account);
    }

    @Transactional
    public AccountResponse deposit(String accountNumber, BigDecimal amount, String description, String email) {
        Account account = lockAccount(accountNumber);
        checkOwnership(account, email);
        account.credit(amount);
        transactionRepository.save(new BankTransaction(TransactionType.DEPOSIT, amount, null, accountNumber,
                description == null ? "Cash deposit" : description));
        auditService.recordSuccess(email, "DEPOSIT", amount + " into " + accountNumber);
        return AccountResponse.from(account);
    }

    @Transactional
    public AccountResponse withdraw(String accountNumber, BigDecimal amount, String description, String email) {
        try {
            Account account = lockAccount(accountNumber);
            checkOwnership(account, email);
            account.debit(amount); // throws InsufficientFundsException if the balance is too low
            transactionRepository.save(new BankTransaction(TransactionType.WITHDRAWAL, amount, accountNumber, null,
                    description == null ? "Cash withdrawal" : description));
            auditService.recordSuccess(email, "WITHDRAW", amount + " from " + accountNumber);
            return AccountResponse.from(account);
        } catch (BankingException e) {
            auditService.recordFailure(email, "WITHDRAW", amount + " from " + accountNumber + ": " + e.getMessage());
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getStatement(String accountNumber, String email, int page, int size) {
        Account account = findAccount(accountNumber);
        checkOwnership(account, email);
        int safeSize = Math.min(Math.max(size, 1), 100);
        return transactionRepository.findStatement(accountNumber, PageRequest.of(Math.max(page, 0), safeSize))
                .map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAllAccounts() {
        return accountRepository.findAll().stream().map(AccountResponse::from).toList();
    }

    private Account findAccount(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
    }

    private Account lockAccount(String accountNumber) {
        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
    }

    private void checkOwnership(Account account, String email) {
        if (!account.isOwnedBy(email)) {
            throw new AccountAccessDeniedException(account.getAccountNumber());
        }
    }

    /** Account numbers look like HB1234567890 and are unique. */
    private String generateAccountNumber() {
        String number;
        do {
            number = "HB" + String.format("%010d", RANDOM.nextLong(10_000_000_000L));
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }
}
