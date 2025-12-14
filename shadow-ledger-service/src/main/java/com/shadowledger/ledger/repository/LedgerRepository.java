package com.shadowledger.ledger.repository;

import com.shadowledger.ledger.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {

    boolean existsByEventId(String eventId);

    @Query(value = "SELECT SUM(CASE WHEN type='credit' THEN amount ELSE -amount END) FROM ledger WHERE account_id = ?1", nativeQuery = true)
    Double getBalance(String accountId);

    // Requirement: Compute shadow balance using at least one SQL window function.
    // This query calculates the running balance and picks the latest one.
    @Query(value = """
            SELECT balance FROM (
              SELECT
                event_id,
                timestamp,
                SUM(CASE WHEN type='credit' THEN amount ELSE -amount END)
                  OVER (PARTITION BY account_id ORDER BY timestamp, event_id) as balance
              FROM ledger
              WHERE account_id = ?1
            ) as sub
            ORDER BY timestamp DESC, event_id DESC
            LIMIT 1
            """, nativeQuery = true)
    Double getBalanceViaWindowFunction(String accountId);

    @Query(value = "SELECT event_id FROM ledger WHERE account_id = ?1 ORDER BY timestamp DESC, event_id DESC LIMIT 1", nativeQuery = true)
    String getLastEventId(String accountId);
}
