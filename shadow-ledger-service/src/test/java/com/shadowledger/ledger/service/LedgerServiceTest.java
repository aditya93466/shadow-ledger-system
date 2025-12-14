package com.shadowledger.ledger.service;

import com.shadowledger.ledger.model.LedgerEntry;
import com.shadowledger.ledger.repository.LedgerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class LedgerServiceTest {

    @Mock
    private LedgerRepository repo;

    @InjectMocks
    private LedgerService service;

    @Test
    public void testProcessEvent_NegativeBalance() {
        LedgerEntry entry = new LedgerEntry();
        entry.setEventId("E1");
        entry.setAccountId("A1");
        entry.setType("debit");
        entry.setAmount(100.0);

        when(repo.existsByEventId("E1")).thenReturn(false);
        when(repo.getBalance("A1")).thenReturn(50.0); // Insufficient

        assertThrows(com.shadowledger.ledger.exception.InsufficientFundsException.class,
                () -> service.processEvent(entry));

        verify(repo, never()).save(entry);
    }
}
