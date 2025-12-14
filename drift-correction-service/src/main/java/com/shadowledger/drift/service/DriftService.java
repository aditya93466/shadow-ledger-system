package com.shadowledger.drift.service;

import com.shadowledger.drift.repository.DriftRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DriftService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DriftService.class);

    private final DriftRepository repo;
    private final KafkaTemplate<String, Object> kafka;

    public DriftService(DriftRepository repo, KafkaTemplate<String, Object> kafka) {
        this.repo = repo;
        this.kafka = kafka;
    }

    public boolean processCbsReport(List<Map<String, Object>> report) {
        boolean correctionGenerated = false;

        for (Map<String, Object> entry : report) {
            String accountId = (String) entry.get("accountId");
            Number reportBalNum = (Number) entry.get("reportedBalance");
            double reportedBalance = reportBalNum.doubleValue();

            Double shadowBalance = repo.getBalance(accountId);
            if (shadowBalance == null) {
                // If account doesn't exist in shadow ledger, we assume 0?
                // Or should we treat it as 0.
                shadowBalance = 0.0;
            }

            double drift = reportedBalance - shadowBalance;

            // Log the check for audit
            // We need to log drift amount even if 0? Requirement: "Logs include... drift
            // amount"
            // Let's log if drift is significant? Or always?
            // "Logs include: accountId, reportedBalance, shadowBalance, drift amount,
            // correction eventId"
            // Usually this means "When a correction happens". But audit trails might want
            // all.
            // Let's defer strict logging to "Drift Detected" block to avoid spam,
            // but for "Audit-safe", maybe log all?
            // The requirement lists "correction eventId", which only exists if correction
            // happens.
            // So implicit scope is "On Correction".

            if (Math.abs(drift) > 0.0001) { // Use small epsilon for double comparison
                String type = drift > 0 ? "credit" : "debit";
                double amount = Math.abs(drift);
                String eventId = "CORR-" + UUID.randomUUID().toString();

                Map<String, Object> correctionEvent = Map.of(
                        "eventId", eventId,
                        "accountId", accountId,
                        "type", type,
                        "amount", amount,
                        "timestamp", System.currentTimeMillis());

                try {
                    // Fix: Use accountId as Key
                    kafka.send("transactions.corrections", accountId, correctionEvent).get(); // Sync send to ensure
                                                                                              // durability/handling
                                                                                              // errors
                    correctionGenerated = true;

                    log.info("Drift detected. accountId={}, reportedBalance={}, shadowBalance={}, drift={}, eventId={}",
                            accountId, reportedBalance, shadowBalance, drift, eventId);

                } catch (Exception e) {
                    log.error("Failed to publish correction event for accountId={}", accountId, e);
                    throw new RuntimeException("Kafka publication failed", e);
                }
            } else {
                log.debug("No drift for accountId={}", accountId);
            }
        }
        return correctionGenerated;
    }

    public void manualCorrection(String accountId, double amount, String type) throws Exception {
        String eventId = "MANUAL-" + UUID.randomUUID().toString();
        Map<String, Object> correctionEvent = Map.of(
                "eventId", eventId,
                "accountId", accountId,
                "type", type,
                "amount", amount,
                "timestamp", System.currentTimeMillis());

        kafka.send("transactions.corrections", accountId, correctionEvent).get();
        log.info("Manual correction published. eventId={}, accountId={}, amount={}, type={}", eventId, accountId,
                amount, type);
    }
}
