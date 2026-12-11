package com.hemanth.banking.service;

import com.hemanth.banking.dto.AccountResponse;
import com.hemanth.banking.entity.Account;
import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.Role;
import com.hemanth.banking.entity.TransactionType;
import com.hemanth.banking.entity.User;
import com.hemanth.banking.exception.AccountAccessDeniedException;
import com.hemanth.banking.exception.InsufficientFundsException;
import com.hemanth.banking.exception.ResourceNotFoundException;
import com.hemanth.banking.repository.AccountRepository;
import com.hemanth.banking.repository.BankTransactionRepository;
import com.hemanth.banking.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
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

/** Unit tests: the repositories are mocked, so only the business logic is tested. */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final String OWNER = "ravi@example.com";
    private static final String ACC = "HB0000000001";

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BankTransactionRepository transactionRepository;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private AccountService accountService;

    private Account account;

    @BeforeEach
    void setUp() {
        User owner = new User("Ravi", OWNER, "hash", Role.CUSTOMER);
        account = new Account(ACC, owner);
        account.credit(new BigDecimal("1000.00"));
    }

    @Test
    void depositIncreasesBalanceAndRecordsTransaction() {
        when(accountRepository.findByAccountNumberForUpdate(ACC)).thenReturn(Optional.of(account));

        AccountResponse response = accountService.deposit(ACC, new BigDecimal("250.50"), null, OWNER);

        assertThat(response.balance()).isEqualByComparingTo("1250.50");
        ArgumentCaptor<BankTransaction> captor = ArgumentCaptor.forClass(BankTransaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(captor.getValue().getTargetAccountNumber()).isEqualTo(ACC);
    }

    @Test
    void withdrawMoreThanBalanceIsRejectedAndAudited() {
        when(accountRepository.findByAccountNumberForUpdate(ACC)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.withdraw(ACC, new BigDecimal("5000"), null, OWNER))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(account.getBalance()).isEqualByComparingTo("1000.00");
        verify(transactionRepository, never()).save(any());
        verify(auditService).recordFailure(eq(OWNER), eq("WITHDRAW"), anyString());
    }

    @Test
    void customerCannotUseSomeoneElsesAccount() {
        when(accountRepository.findByAccountNumberForUpdate(ACC)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> accountService.deposit(ACC, BigDecimal.TEN, null, "intruder@example.com"))
                .isInstanceOf(AccountAccessDeniedException.class);
        assertThat(account.getBalance()).isEqualByComparingTo("1000.00");
    }

    @Test
    void unknownAccountGives404() {
        when(accountRepository.findByAccountNumber("HB9999999999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount("HB9999999999", OWNER))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
