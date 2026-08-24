package com.payos.service.rail;

import com.payos.service.TransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class BatchSettlementScheduler {

    private static final Logger log = LoggerFactory.getLogger(BatchSettlementScheduler.class);
    private final TransactionService transactionService;

    public BatchSettlementScheduler(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * Periodic ACH batch clearing job.
     * Runs every 30 seconds to simulate automated clearing house batch settlement windows.
     */
    @Scheduled(fixedDelayString = "${payos.rail.ach.batch-interval-ms:30000}", initialDelay = 10000)
    public void runAchBatchSettlement() {
        try {
            List<UUID> settled = transactionService.settlePendingAchBatch();
            if (!settled.isEmpty()) {
                log.info("Automated ACH Batch Job successfully settled {} transactions: {}", settled.size(), settled);
            }
        } catch (Exception e) {
            log.error("ACH Batch Settlement Job error: {}", e.getMessage());
        }
    }
}
