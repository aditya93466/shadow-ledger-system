package com.shadowledger.event.controller;

import com.shadowledger.event.model.EventRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
public class EventController {

    private final KafkaTemplate<String, Object> kafka;
    private final com.shadowledger.event.repository.EventLogRepository repo;

    public EventController(KafkaTemplate<String, Object> kafka,
            com.shadowledger.event.repository.EventLogRepository repo) {
        this.kafka = kafka;
        this.repo = repo;
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EventController.class);

    @PostMapping
    public ResponseEntity<?> create(@RequestBody EventRequest event) {
        // 1. Validation
        if (event.getEventId() == null || event.getEventId().isBlank()) {
            return ResponseEntity.badRequest().body("Missing eventId");
        }
        if (event.getAccountId() == null || event.getAccountId().isBlank()) {
            return ResponseEntity.badRequest().body("Missing accountId");
        }
        if (event.getAmount() <= 0) {
            return ResponseEntity.badRequest().body("Amount must be positive");
        }
        if (event.getType() == null || (!"credit".equals(event.getType()) && !"debit".equals(event.getType()))) {
            return ResponseEntity.badRequest().body("Pixel type must be credit or debit");
        }
        if (event.getTimestamp() == 0) {
            return ResponseEntity.badRequest().body("Missing timestamp");
        }

        // 2. Idempotency / Deduplication (DB Backed)
        if (repo.existsById(event.getEventId())) {
            log.warn("Duplicate event rejected (DB): eventId={}, accountId={}", event.getEventId(),
                    event.getAccountId());
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Duplicate eventId");
        }

        // 3. Persistence & Kafka Production
        try {
            // Persist first (WAL pattern - Write Ahead Log)
            com.shadowledger.event.model.EventLog eventLog = new com.shadowledger.event.model.EventLog(
                    event.getEventId(),
                    event.getAccountId(),
                    event.getType(),
                    event.getAmount(),
                    event.getTimestamp());
            repo.save(eventLog);

            log.info("Ingesting event: eventId={}, accountId={}, type={}", event.getEventId(), event.getAccountId(),
                    event.getType());
            // Key = accountId (Guarantees ordering per account)
            kafka.send("transactions.raw", event.getAccountId(), event).get();
        } catch (Exception e) {
            log.error("Ingestion failed for eventId={}", event.getEventId(), e);
            // If Kafka fails, we might have saved to DB.
            // Strictly speaking, we should wrap this in a transaction or delete if kafka
            // fails,
            // BUT if we delete, we risk reprocessing.
            // Better to keep it in DB? Or remove?
            // If we keep in DB but didn't send to Kafka, re-submit fails Idempotency.
            // So we should roll back DB save if Kafka fails.
            try {
                repo.deleteById(event.getEventId());
            } catch (Exception ex) {
                log.error("Failed to rollback DB for eventId={}", event.getEventId(), ex);
            }
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("System unavailable");
        }

        return ResponseEntity.accepted().build();
    }
}
