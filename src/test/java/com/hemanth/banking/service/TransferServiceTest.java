package com.hemanth.banking.service;

import com.hemanth.banking.dto.TransactionResponse;
import com.hemanth.banking.dto.TransferRequest;
import com.hemanth.banking.entity.Account;
import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.Role;
import com.hemanth.banking.entity.TransactionType;
import com.hemanth.banking.entity.User;
import com.hemanth.banking.exception.InsufficientFundsException;
import com.hemanth.banking.exception.InvalidTransferException;
import com.hemanth.banking.repository.AccountRepository;
import com.hemanth.banking.repository.BankTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    private static final String OWNER = "ravi@example.com";

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private BankTransactionRepository transactionRepository;
    @Mock
    private AuditService auditService;

    private TransferService transferService;
    private Account source;
    private Account target;

    @BeforeEach
    void setUp() {
        transferService = new TransferService(accountRepository, transactionRepository, auditService,
                new BigDecimal("50000"));
        source = new Account("HB0000000001", new User("Ravi", OWNER, "hash", Role.CUSTOMER));
        source.credit(new BigDecimal("10000"));
        target = new Account("HB0000000002", new User("Priya", "priya@example.com", "hash", Role.CUSTOMER));
    }

    private void stubAccounts() {
        when(accountRepository.findByAccountNumberForUpdate("HB0000000001")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumberForUpdate("HB0000000002")).thenReturn(Optional.of(target));
    }

    @Test
    void transferMovesMoneyBetweenAccounts() {
        stubAccounts();
        when(transactionRepository.sumOutgoingSince(eq("HB0000000001"), eq(TransactionType.TRANSFER), any()))
                .thenReturn(BigDecimal.ZERO);
        when(transactionRepository.save(any(BankTransaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = transferService.transfer(
                new TransferRequest("HB0000000001", "HB0000000002", new BigDecimal("2500"), "Rent"), OWNER);

        assertThat(source.getBalance()).isEqualByComparingTo("7500");
        assertThat(target.getBalance()).isEqualByComparingTo("2500");
        assertThat(response.type()).isEqualTo(TransactionType.TRANSFER);
        verify(auditService).recordSuccess(eq(OWNER), eq("TRANSFER"), anyString());
    }

    @Test
    void transferToSameAccountIsRejected() {
        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest("HB0000000001", "HB0000000001", BigDecimal.TEN, null), OWNER))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("same account");
        verify(auditService).recordFailure(eq(OWNER), eq("TRANSFER"), anyString());
    }

    @Test
    void transferOverDailyLimitIsRejected() {
        stubAccounts();
        when(transactionRepository.sumOutgoingSince(eq("HB0000000001"), eq(TransactionType.TRANSFER), any()))
                .thenReturn(new BigDecimal("49000"));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest("HB0000000001", "HB0000000002", new BigDecimal("2000"), null), OWNER))
                .isInstanceOf(InvalidTransferException.class)
                .hasMessageContaining("Daily transfer limit");

        assertThat(source.getBalance()).isEqualByComparingTo("10000");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferWithInsufficientBalanceIsRejected() {
        stubAccounts();
        when(transactionRepository.sumOutgoingSince(eq("HB0000000001"), eq(TransactionType.TRANSFER), any()))
                .thenReturn(BigDecimal.ZERO);

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest("HB0000000001", "HB0000000002", new BigDecimal("20000"), null), OWNER))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(target.getBalance()).isEqualByComparingTo("0");
        verify(auditService).recordFailure(eq(OWNER), eq("TRANSFER"), anyString());
    }
}
