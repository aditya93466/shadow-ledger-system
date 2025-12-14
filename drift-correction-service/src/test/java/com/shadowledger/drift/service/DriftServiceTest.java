package com.shadowledger.drift.service;

import com.shadowledger.drift.repository.DriftRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class DriftServiceTest {

    @Mock
    private DriftRepository repo;

    @Mock
    private KafkaTemplate<String, Object> kafka;

    @InjectMocks
    private DriftService service;

    @Test
    public void testProcessCbsReport_DriftDetected() {
        // Reported: 100, Shadow: 60 => Diff: 40 (Missing Credit)
        Map<String, Object> entry = Map.of("accountId", "A1", "reportedBalance", 100.0);
        List<Map<String, Object>> report = List.of(entry);

        when(repo.getBalance("A1")).thenReturn(60.0);

        service.processCbsReport(report);

        verify(kafka).send(eq("transactions.corrections"), any(Map.class));
    }

    @Test
    public void testProcessCbsReport_NoDrift() {
        // Reported: 100, Shadow: 100 => Diff: 0
        Map<String, Object> entry = Map.of("accountId", "A1", "reportedBalance", 100.0);
        List<Map<String, Object>> report = List.of(entry);

        when(repo.getBalance("A1")).thenReturn(100.0);

        service.processCbsReport(report);

        verify(kafka, never()).send(any(), any());
    }
}
