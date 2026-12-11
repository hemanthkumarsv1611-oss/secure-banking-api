package com.hemanth.banking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One money movement. Rows are only ever inserted, never updated: the history of an account
 * is its list of transactions, which is what a bank statement shows.
 */
@Entity
@Table(name = "transactions", indexes = {
        @Index(name = "idx_txn_source", columnList = "sourceAccountNumber"),
        @Index(name = "idx_txn_target", columnList = "targetAccountNumber")
})
public class BankTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    /** Account the money left. Empty for deposits. */
    private String sourceAccountNumber;

    /** Account the money went to. Empty for withdrawals. */
    private String targetAccountNumber;

    private String description;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected BankTransaction() {
        // required by JPA
    }

    public BankTransaction(TransactionType type, BigDecimal amount, String sourceAccountNumber,
                           String targetAccountNumber, String description) {
        this.type = type;
        this.amount = amount;
        this.sourceAccountNumber = sourceAccountNumber;
        this.targetAccountNumber = targetAccountNumber;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getSourceAccountNumber() {
        return sourceAccountNumber;
    }

    public String getTargetAccountNumber() {
        return targetAccountNumber;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
