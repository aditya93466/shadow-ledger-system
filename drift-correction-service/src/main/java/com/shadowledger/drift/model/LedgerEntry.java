package com.shadowledger.drift.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ledger")
public class LedgerEntry {
    @Id
    private Long id;
    private String accountId;
    private String type;
    private double amount;
    private long timestamp;

    // Getters
    public Long getId() {
        return id;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getType() {
        return type;
    }

    public double getAmount() {
        return amount;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
