package com.payos.controller;

import com.payos.dto.AnomalyFlagResponse;
import com.payos.service.AnomalyDetectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/anomalies")
@Tag(name = "Compliance & Anomalies", description = "Risk rules, velocity monitoring, round-trip detection, and flagged transactions")
public class AnomalyController {

    private final AnomalyDetectionService anomalyDetectionService;

    public AnomalyController(AnomalyDetectionService anomalyDetectionService) {
        this.anomalyDetectionService = anomalyDetectionService;
    }

    @GetMapping
    @Operation(summary = "List all flagged anomalies", description = "Retrieves all AML/BSA anomaly flags ordered by creation date")
    public ResponseEntity<List<AnomalyFlagResponse>> listAnomalies(@RequestParam(defaultValue = "false") boolean openOnly) {
        if (openOnly) {
            return ResponseEntity.ok(anomalyDetectionService.listOpenAnomalies());
        }
        return ResponseEntity.ok(anomalyDetectionService.listAllAnomalies());
    }

    @PostMapping("/scan/{accountId}")
    @Operation(summary = "Scan an account for anomalies", description = "Executes fraud & velocity rules across recent account transaction history")
    public ResponseEntity<List<AnomalyFlagResponse>> scanAccount(
            @PathVariable UUID accountId,
            @RequestParam(defaultValue = "24") int lookbackHours) {

        return ResponseEntity.ok(anomalyDetectionService.scanAccount(accountId, lookbackHours).stream()
                .map(AnomalyFlagResponse::from)
                .toList());
    }
}
