package com.shadowledger.drift.repository;

import com.shadowledger.drift.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DriftRepository extends JpaRepository<LedgerEntry, Long> {

    @Query(value = "SELECT SUM(CASE WHEN type='credit' THEN amount ELSE -amount END) FROM ledger WHERE account_id = ?1", nativeQuery = true)
    Double getBalance(String accountId);
}
