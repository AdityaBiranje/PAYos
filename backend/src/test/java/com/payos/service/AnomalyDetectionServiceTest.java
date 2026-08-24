package com.payos.service;

import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.*;
import com.payos.repository.AnomalyFlagRepository;
import com.payos.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnomalyDetectionServiceTest {

    @Mock
    private AnomalyFlagRepository anomalyFlagRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private AnomalyDetectionService anomalyDetectionService;

    private UUID accountA;
    private UUID accountB;

    @BeforeEach
    void setUp() {
        anomalyDetectionService = new AnomalyDetectionService(
                anomalyFlagRepository,
                transactionRepository,
                new BigDecimal("10000.00"), // Large amount threshold
                3,                          // Velocity max txns
                5,                          // Velocity window minutes
                30                          // Round trip window minutes
        );

        accountA = UUID.randomUUID();
        accountB = UUID.randomUUID();

        when(anomalyFlagRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("Should flag LARGE_AMOUNT when transaction meets or exceeds threshold")
    void testLargeAmountDetection() {
        Transaction tx = new Transaction(
                UUID.randomUUID(), "REQ-LARGE", accountA, accountB,
                new BigDecimal("50000.00"), "USD", PaymentRail.WIRE, TransactionStatus.SETTLED,
                TransactionType.TRANSFER, Instant.now(), Instant.now(), null
        );

        List<AnomalyFlag> flags = anomalyDetectionService.evaluateTransaction(tx);

        assertThat(flags).isNotEmpty();
        assertThat(flags).anyMatch(f -> f.getFlagType() == AnomalyFlagType.LARGE_AMOUNT && f.getSeverity() == AnomalySeverity.HIGH);
    }

    @Test
    @DisplayName("Should flag VELOCITY when more than 3 transactions occur within 5 minutes")
    void testVelocityDetection() {
        Instant now = Instant.now();
        Transaction tx1 = new Transaction(UUID.randomUUID(), "REQ-V1", accountA, accountB, new BigDecimal("100.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED, TransactionType.TRANSFER, now.minus(4, ChronoUnit.MINUTES), now, null);
        Transaction tx2 = new Transaction(UUID.randomUUID(), "REQ-V2", accountA, accountB, new BigDecimal("100.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED, TransactionType.TRANSFER, now.minus(3, ChronoUnit.MINUTES), now, null);
        Transaction tx3 = new Transaction(UUID.randomUUID(), "REQ-V3", accountA, accountB, new BigDecimal("100.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED, TransactionType.TRANSFER, now.minus(2, ChronoUnit.MINUTES), now, null);
        Transaction tx4 = new Transaction(UUID.randomUUID(), "REQ-V4", accountA, accountB, new BigDecimal("100.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED, TransactionType.TRANSFER, now.minus(1, ChronoUnit.MINUTES), now, null);

        Transaction currentTx = new Transaction(
                UUID.randomUUID(), "REQ-V5", accountA, accountB,
                new BigDecimal("100.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED,
                TransactionType.TRANSFER, now, now, null
        );

        when(transactionRepository.findRecentByAccount(any(), any()))
                .thenReturn(List.of(tx1, tx2, tx3, tx4, currentTx));

        List<AnomalyFlag> flags = anomalyDetectionService.evaluateTransaction(currentTx);

        assertThat(flags).isNotEmpty();
        assertThat(flags).anyMatch(f -> f.getFlagType() == AnomalyFlagType.VELOCITY);
    }

    @Test
    @DisplayName("Should flag ROUND_TRIP when funds cycle between two accounts within 30 minutes")
    void testRoundTripDetection() {
        Instant now = Instant.now();
        // Prior transaction: Account B sent $500 to Account A
        Transaction priorTx = new Transaction(
                UUID.randomUUID(), "REQ-RT-1", accountB, accountA,
                new BigDecimal("500.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED,
                TransactionType.TRANSFER, now.minus(10, ChronoUnit.MINUTES), now.minus(10, ChronoUnit.MINUTES), null
        );

        // Current transaction: Account A sends $500 back to Account B
        Transaction currentTx = new Transaction(
                UUID.randomUUID(), "REQ-RT-2", accountA, accountB,
                new BigDecimal("500.00"), "USD", PaymentRail.RTP, TransactionStatus.SETTLED,
                TransactionType.TRANSFER, now, now, null
        );

        when(transactionRepository.findRecentByAccount(any(), any()))
                .thenReturn(List.of(priorTx, currentTx));

        List<AnomalyFlag> flags = anomalyDetectionService.evaluateTransaction(currentTx);

        assertThat(flags).isNotEmpty();
        assertThat(flags).anyMatch(f -> f.getFlagType() == AnomalyFlagType.ROUND_TRIP);
    }
}
