package com.payos.service;

import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.AnomalyFlagType;
import com.payos.domain.enums.AnomalySeverity;
import com.payos.domain.enums.AnomalyStatus;
import com.payos.dto.AnomalyFlagResponse;
import com.payos.repository.AnomalyFlagRepository;
import com.payos.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AnomalyDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AnomalyDetectionService.class);

    private final AnomalyFlagRepository anomalyFlagRepository;
    private final TransactionRepository transactionRepository;

    private final BigDecimal largeAmountThreshold;
    private final int velocityMaxTxns;
    private final int velocityWindowMinutes;
    private final int roundTripWindowMinutes;

    public AnomalyDetectionService(
            AnomalyFlagRepository anomalyFlagRepository,
            TransactionRepository transactionRepository,
            @Value("${payos.anomaly.large-amount-threshold:10000.00}") BigDecimal largeAmountThreshold,
            @Value("${payos.anomaly.velocity-max-txns:3}") int velocityMaxTxns,
            @Value("${payos.anomaly.velocity-window-minutes:5}") int velocityWindowMinutes,
            @Value("${payos.anomaly.round-trip-window-minutes:30}") int roundTripWindowMinutes) {
        this.anomalyFlagRepository = anomalyFlagRepository;
        this.transactionRepository = transactionRepository;
        this.largeAmountThreshold = largeAmountThreshold;
        this.velocityMaxTxns = velocityMaxTxns;
        this.velocityWindowMinutes = velocityWindowMinutes;
        this.roundTripWindowMinutes = roundTripWindowMinutes;
    }

    /**
     * Evaluates all compliance and fraud rules against a newly created or existing transaction.
     */
    @Transactional
    public List<AnomalyFlag> evaluateTransaction(Transaction tx) {
        List<AnomalyFlag> flags = new ArrayList<>();
        if (tx == null) {
            return flags;
        }

        // Rule 1: Large Amount Threshold
        if (tx.getAmount().compareTo(largeAmountThreshold) >= 0) {
            AnomalySeverity severity = tx.getAmount().compareTo(largeAmountThreshold.multiply(BigDecimal.valueOf(5))) >= 0
                    ? AnomalySeverity.HIGH : AnomalySeverity.MEDIUM;
            AnomalyFlag flag = new AnomalyFlag(
                    UUID.randomUUID(),
                    tx.getId(),
                    AnomalyFlagType.LARGE_AMOUNT,
                    severity,
                    String.format("High-value transaction: $%s exceeds threshold of $%s (Rail: %s)",
                            tx.getAmount(), largeAmountThreshold, tx.getRail()),
                    AnomalyStatus.OPEN,
                    Instant.now()
            );
            flags.add(flag);
        }

        // Rule 2: Velocity Check (N transactions in X minutes on fromAccount or toAccount)
        if (tx.getFromAccountId() != null) {
            Instant since = tx.getCreatedAt().minus(velocityWindowMinutes, ChronoUnit.MINUTES);
            List<Transaction> recentFrom = transactionRepository.findRecentByAccount(tx.getFromAccountId(), since);
            if (recentFrom.size() > velocityMaxTxns) {
                AnomalySeverity severity = recentFrom.size() > (velocityMaxTxns * 2) ? AnomalySeverity.HIGH : AnomalySeverity.MEDIUM;
                AnomalyFlag flag = new AnomalyFlag(
                        UUID.randomUUID(),
                        tx.getId(),
                        AnomalyFlagType.VELOCITY,
                        severity,
                        String.format("High velocity detected: %d transactions in the last %d minutes for account %s",
                                recentFrom.size(), velocityWindowMinutes, tx.getFromAccountId()),
                        AnomalyStatus.OPEN,
                        Instant.now()
                );
                flags.add(flag);
            }
        }

        // Rule 3: Round-Trip (A -> B, then B -> A within window)
        if (tx.getFromAccountId() != null && tx.getToAccountId() != null) {
            Instant roundTripSince = tx.getCreatedAt().minus(roundTripWindowMinutes, ChronoUnit.MINUTES);
            List<Transaction> recentTransactions = transactionRepository.findRecentByAccount(tx.getFromAccountId(), roundTripSince);

            boolean hasCounterpart = recentTransactions.stream()
                    .anyMatch(prior -> !prior.getId().equals(tx.getId()) &&
                            tx.getFromAccountId().equals(prior.getToAccountId()) &&
                            tx.getToAccountId().equals(prior.getFromAccountId()) &&
                            prior.getAmount().subtract(tx.getAmount()).abs().compareTo(BigDecimal.valueOf(50.00)) <= 0);

            if (hasCounterpart) {
                AnomalyFlag flag = new AnomalyFlag(
                        UUID.randomUUID(),
                        tx.getId(),
                        AnomalyFlagType.ROUND_TRIP,
                        AnomalySeverity.HIGH,
                        String.format("Potential round-trip funds cycling detected between account %s and %s within %d minutes",
                                tx.getFromAccountId(), tx.getToAccountId(), roundTripWindowMinutes),
                        AnomalyStatus.OPEN,
                        Instant.now()
                );
                flags.add(flag);
            }
        }

        // Rule 4: Unusual Time + Elevated Amount
        ZonedDateTime txTimeUtc = tx.getCreatedAt().atZone(ZoneOffset.UTC);
        int hour = txTimeUtc.getHour();
        if ((hour >= 1 && hour <= 4) && tx.getAmount().compareTo(BigDecimal.valueOf(5000.00)) >= 0) {
            AnomalyFlag flag = new AnomalyFlag(
                    UUID.randomUUID(),
                    tx.getId(),
                    AnomalyFlagType.UNUSUAL_TIME,
                    AnomalySeverity.MEDIUM,
                    String.format("Transaction of $%s processed during unusual off-peak hours (%02d:00 UTC)",
                            tx.getAmount(), hour),
                    AnomalyStatus.OPEN,
                    Instant.now()
            );
            flags.add(flag);
        }

        if (!flags.isEmpty()) {
            List<AnomalyFlag> saved = anomalyFlagRepository.saveAll(flags);
            log.warn("Flagged {} anomalies for transaction {}", saved.size(), tx.getId());
            return saved;
        }

        return flags;
    }

    /**
     * Performs a comprehensive anomaly scan across recent history for a given account.
     */
    @Transactional
    public List<AnomalyFlag> scanAccount(UUID accountId, int lookbackHours) {
        Instant since = Instant.now().minus(lookbackHours, ChronoUnit.HOURS);
        List<Transaction> transactions = transactionRepository.findRecentByAccount(accountId, since);
        List<AnomalyFlag> allFlags = new ArrayList<>();

        for (Transaction tx : transactions) {
            if (!anomalyFlagRepository.existsByTransactionId(tx.getId())) {
                List<AnomalyFlag> flags = evaluateTransaction(tx);
                allFlags.addAll(flags);
            }
        }
        return allFlags;
    }

    @Transactional(readOnly = true)
    public List<AnomalyFlagResponse> listAllAnomalies() {
        return anomalyFlagRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(AnomalyFlagResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AnomalyFlagResponse> listOpenAnomalies() {
        return anomalyFlagRepository.findByStatusOrderByCreatedAtDesc(AnomalyStatus.OPEN).stream()
                .map(AnomalyFlagResponse::from)
                .toList();
    }
}
