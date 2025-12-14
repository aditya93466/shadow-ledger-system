package com.shadowledger.drift.controller;

// import org.springframework.kafka.core.KafkaTemplate; // removed unused import
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class DriftController {

    private final com.shadowledger.drift.service.DriftService service;

    public DriftController(com.shadowledger.drift.service.DriftService service) {
        this.service = service;
    }

    @PostMapping("/drift-check")
    public org.springframework.http.ResponseEntity<Void> drift(
            @RequestBody java.util.List<Map<String, Object>> report) {
        if (report == null || report.isEmpty()) {
            return org.springframework.http.ResponseEntity.badRequest().build();
        }

        try {
            boolean correctionMade = service.processCbsReport(report);
            if (correctionMade) {
                return org.springframework.http.ResponseEntity.accepted().build(); // 202 Accepted
            } else {
                return org.springframework.http.ResponseEntity.ok().build(); // 200 OK
            }
        } catch (org.springframework.dao.DataAccessException e) {
            // DB connectivity issues
            return org.springframework.http.ResponseEntity
                    .status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).build();
        } catch (RuntimeException e) {
            // Check if it's our wrapped Kafka exception
            if (e.getCause() instanceof java.util.concurrent.ExecutionException
                    || e.getCause() instanceof java.util.concurrent.TimeoutException) {
                return org.springframework.http.ResponseEntity
                        .status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).build();
            }
            // Otherwise generic
            return org.springframework.http.ResponseEntity
                    .status(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            return org.springframework.http.ResponseEntity
                    .status(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/correct/{accountId}")
    public org.springframework.http.ResponseEntity<Void> correct(
            @PathVariable String accountId,
            @RequestBody Map<String, Object> correctionDetail) {
        // Requirement: "This endpoint publishes a correction event directly."
        // We will delegate to a new service method
        try {
            double amount = 0.0;
            if (correctionDetail.containsKey("amount")) {
                amount = Double.parseDouble(correctionDetail.get("amount").toString());
            }
            String type = (String) correctionDetail.get("type");

            service.manualCorrection(accountId, amount, type);
            return org.springframework.http.ResponseEntity.accepted().build();
        } catch (Exception e) {
            return org.springframework.http.ResponseEntity.internalServerError().build();
        }
    }
}
