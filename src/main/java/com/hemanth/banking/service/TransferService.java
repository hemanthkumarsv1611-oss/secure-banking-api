package com.hemanth.banking.service;

import com.hemanth.banking.dto.TransactionResponse;
import com.hemanth.banking.dto.TransferRequest;
import com.hemanth.banking.entity.Account;
import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.TransactionType;
import com.hemanth.banking.exception.AccountAccessDeniedException;
import com.hemanth.banking.exception.BankingException;
import com.hemanth.banking.exception.InvalidTransferException;
import com.hemanth.banking.exception.ResourceNotFoundException;
import com.hemanth.banking.repository.AccountRepository;
import com.hemanth.banking.repository.BankTransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Moves money between two accounts.
 *
 * Key ideas this class shows:
 * 1. Atomicity: @Transactional makes debit + credit + history one unit. If anything fails,
 *    everything is rolled back, so money is never lost or created.
 * 2. Concurrency: both account rows are locked (SELECT ... FOR UPDATE) for the duration.
 * 3. Deadlock avoidance: rows are always locked in the same order (sorted account number),
 *    so two opposite transfers (A->B and B->A) cannot wait for each other forever.
 * 4. Business rules: no transfer to the same account, ownership check, daily limit.
 */
@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final BankTransactionRepository transactionRepository;
    private final AuditService auditService;
    private final BigDecimal dailyTransferLimit;

    public TransferService(AccountRepository accountRepository, BankTransactionRepository transactionRepository,
                           AuditService auditService,
                           @Value("${banking.daily-transfer-limit}") BigDecimal dailyTransferLimit) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.auditService = auditService;
        this.dailyTransferLimit = dailyTransferLimit;
    }

    @Transactional
    public TransactionResponse transfer(TransferRequest request, String email) {
        String from = request.fromAccount();
        String to = request.toAccount();
        BigDecimal amount = request.amount();
        String summary = amount + " from " + from + " to " + to;

        try {
            if (from.equals(to)) {
                throw new InvalidTransferException("Cannot transfer to the same account");
            }

            // Lock both rows in a fixed order to avoid deadlocks
            String firstToLock = from.compareTo(to) < 0 ? from : to;
            String secondToLock = from.compareTo(to) < 0 ? to : from;
            Account first = lock(firstToLock);
            Account second = lock(secondToLock);
            Account source = first.getAccountNumber().equals(from) ? first : second;
            Account target = source == first ? second : first;

            if (!source.isOwnedBy(email)) {
                throw new AccountAccessDeniedException(from);
            }
            checkDailyLimit(from, amount);

            source.debit(amount);  // throws InsufficientFundsException -> whole transaction rolls back
            target.credit(amount);

            BankTransaction txn = transactionRepository.save(new BankTransaction(
                    TransactionType.TRANSFER, amount, from, to,
                    request.description() == null ? "Fund transfer" : request.description()));
            auditService.recordSuccess(email, "TRANSFER", summary);
            return TransactionResponse.from(txn);
        } catch (BankingException e) {
            // Saved in its own transaction, so it survives the rollback of this one
            auditService.recordFailure(email, "TRANSFER", summary + ": " + e.getMessage());
            throw e;
        }
    }

    private Account lock(String accountNumber) {
        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountNumber));
    }

    private void checkDailyLimit(String accountNumber, BigDecimal amount) {
        BigDecimal sentToday = transactionRepository.sumOutgoingSince(
                accountNumber, TransactionType.TRANSFER, LocalDate.now().atStartOfDay());
        if (sentToday.add(amount).compareTo(dailyTransferLimit) > 0) {
            throw new InvalidTransferException("Daily transfer limit of " + dailyTransferLimit
                    + " exceeded. Already sent today: " + sentToday);
        }
    }
}
