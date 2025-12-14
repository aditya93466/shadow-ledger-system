package com.shadowledger.ledger.consumer;

import com.shadowledger.ledger.model.LedgerEntry;
import com.shadowledger.ledger.exception.InsufficientFundsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class LedgerKafkaConsumer {

    private final com.shadowledger.ledger.service.LedgerService service;

    public LedgerKafkaConsumer(com.shadowledger.ledger.service.LedgerService service) {
        this.service = service;
    }

    @KafkaListener(topics = { "transactions.raw", "transactions.corrections" })
    public void consume(LedgerEntry event) {
        try {
            service.processEvent(event);
        } catch (InsufficientFundsException e) {
            // Business rule rejection: Log and consume (ACK)
            // We do NOT write to DB, and we DO NOT crash the consumer.
            System.err.println(
                    "Transaction Rejected (Insufficient Funds): " + event.getEventId() + " - " + e.getMessage());
        } catch (DataIntegrityViolationException e) {
            // Duplicate event (Race condition found by DB constraint): Log and consume
            // (ACK)
            System.err.println("Transaction Deduped (DB Constraint): " + event.getEventId());
        } catch (Exception e) {
            // System failure (DB Down, etc): Log and THROW (NACK -> Retry)
            // This prevents message loss.
            System.err.println("System Error processing event " + event.getEventId() + ": " + e.getMessage());
            throw e; // Rethrow to trigger Spring Kafka retry
        }
    }
}
