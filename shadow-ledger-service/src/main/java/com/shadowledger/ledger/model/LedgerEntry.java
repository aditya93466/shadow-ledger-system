package com.shadowledger.ledger.model;

import jakarta.persistence.*;

@Entity
@Table(name = "ledger")
public class LedgerEntry {
    @Id
    @GeneratedValue
    private Long id;

    @Column(unique = true)
    private String eventId;

    private String accountId;
    private String type;
    private double amount;
    private long timestamp;
    private java.time.Instant ingestedAt;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public java.time.Instant getIngestedAt() {
        return ingestedAt;
    }

    public void setIngestedAt(java.time.Instant ingestedAt) {
        this.ingestedAt = ingestedAt;
    }
}
