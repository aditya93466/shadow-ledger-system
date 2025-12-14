package com.shadowledger.ledger.service;

import com.shadowledger.ledger.model.LedgerEntry;
import com.shadowledger.ledger.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

    private final LedgerRepository repo;

    public LedgerService(LedgerRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public void processEvent(LedgerEntry event) {
        // 1. Deduplication (Idempotency) - Check application-level duplicate
        if (repo.existsByEventId(event.getEventId())) {
            // Already processed, strict idempotency
            return;
        }

        // 2. Set Ingestion Timestamp (Auditability)
        event.setIngestedAt(java.time.Instant.now());

        // 3. Negative Balance Check
        // If type is DEBIT, we must check if balance - amount < 0
        if ("debit".equalsIgnoreCase(event.getType())) {
            // We use the simple SUM aggregation for efficiency in decision making
            Double currentBalance = repo.getBalance(event.getAccountId());
            if (currentBalance == null) {
                currentBalance = 0.0;
            }
            if (currentBalance - event.getAmount() < 0) {
                // Business Rule Violation - Reject cleanly
                throw new com.shadowledger.ledger.exception.InsufficientFundsException(
                        "Insufficient funds for account: " + event.getAccountId() +
                                ", balance: " + currentBalance + ", debit: " + event.getAmount());
            }
        }

        // 4. Save
        // Note: Ordering is handled by Kafka Partition Key (accountId) + Single
        // Consumer
        // Unique constraint on eventId handles race-condition duplicates if
        // existsByEventId passes
        repo.save(event);
    }
}
