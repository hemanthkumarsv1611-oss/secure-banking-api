package com.hemanth.banking.repository;

import com.hemanth.banking.entity.BankTransaction;
import com.hemanth.banking.entity.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {

    /** Statement: every transaction where the account sent or received money, newest first. */
    @Query("select t from BankTransaction t "
            + "where t.sourceAccountNumber = :accountNumber or t.targetAccountNumber = :accountNumber "
            + "order by t.createdAt desc, t.id desc")
    Page<BankTransaction> findStatement(@Param("accountNumber") String accountNumber, Pageable pageable);

    /** Total sent from an account since a given time, used to enforce the daily transfer limit. */
    @Query("select coalesce(sum(t.amount), 0) from BankTransaction t "
            + "where t.sourceAccountNumber = :accountNumber and t.type = :type and t.createdAt >= :since")
    BigDecimal sumOutgoingSince(@Param("accountNumber") String accountNumber,
                                @Param("type") TransactionType type,
                                @Param("since") LocalDateTime since);
}
