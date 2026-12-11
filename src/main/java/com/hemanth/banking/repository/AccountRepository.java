package com.hemanth.banking.repository;

import com.hemanth.banking.entity.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByOwner_EmailOrderByCreatedAtAsc(String email);

    boolean existsByAccountNumber(String accountNumber);

    /**
     * Loads an account and locks its row (SELECT ... FOR UPDATE) until the transaction ends.
     * Two requests changing the same balance at the same time must wait for each other,
     * otherwise one update could overwrite the other (a "lost update").
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.accountNumber = :accountNumber")
    Optional<Account> findByAccountNumberForUpdate(@Param("accountNumber") String accountNumber);
}
