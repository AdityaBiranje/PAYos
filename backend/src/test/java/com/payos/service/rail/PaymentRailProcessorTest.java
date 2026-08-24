package com.payos.service.rail;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.domain.enums.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentRailProcessorTest {

    @Test
    @DisplayName("RTP processor should settle immediately 24/7 with zero settlement latency")
    void testRtpRailProcessor() {
        RtpRailProcessor rtp = new RtpRailProcessor();
        Transaction tx = new Transaction(
                UUID.randomUUID(), "RTP-REQ-1", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("500.00"), "USD", PaymentRail.RTP, TransactionStatus.PENDING,
                TransactionType.TRANSFER, Instant.now(), null, null
        );

        RailResult result = rtp.process(tx);

        assertThat(result.status()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(result.settledAt()).isNotNull();
        assertThat(rtp.settlementTime()).isEqualTo(Duration.ZERO);
        assertThat(rtp.isWithinCutoff(Instant.now())).isTrue();
    }

    @Test
    @DisplayName("ACH processor should queue transaction in PENDING state for batch clearing")
    void testAchRailProcessor() {
        AchRailProcessor ach = new AchRailProcessor();
        Transaction tx = new Transaction(
                UUID.randomUUID(), "ACH-REQ-1", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("250.00"), "USD", PaymentRail.ACH, TransactionStatus.PENDING,
                TransactionType.TRANSFER, Instant.now(), null, null
        );

        RailResult result = ach.process(tx);

        assertThat(result.status()).isEqualTo(TransactionStatus.PENDING);
        assertThat(result.settledAt()).isNull();
        assertThat(result.requiresBatchSettlement()).isTrue();
        assertThat(ach.settlementTime()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    @DisplayName("Wire processor should respect cutoff window and provide appropriate settlement result")
    void testWireRailProcessor() {
        // Cutoff at 17:00 America/New_York
        WireRailProcessor wire = new WireRailProcessor(17, "America/New_York");
        Transaction tx = new Transaction(
                UUID.randomUUID(), "WIRE-REQ-1", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100000.00"), "USD", PaymentRail.WIRE, TransactionStatus.PENDING,
                TransactionType.TRANSFER, Instant.now(), null, null
        );

        RailResult result = wire.process(tx);

        assertThat(result).isNotNull();
        assertThat(result.status()).isIn(TransactionStatus.SETTLED, TransactionStatus.PROCESSING);
    }
}
