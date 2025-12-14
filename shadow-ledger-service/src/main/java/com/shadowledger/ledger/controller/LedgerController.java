package com.shadowledger.ledger.controller;

import com.shadowledger.ledger.repository.LedgerRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/accounts")
public class LedgerController {

    private final LedgerRepository repo;

    public LedgerController(LedgerRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{id}/shadow-balance")
    public Map<String, Object> balance(@PathVariable String id) {
        Double bal = repo.getBalanceViaWindowFunction(id);
        String lastEvent = repo.getLastEventId(id);

        return Map.of(
                "accountId", id,
                "balance", bal != null ? bal : 0.0,
                "lastEvent", lastEvent != null ? lastEvent : "N/A");
    }
}
