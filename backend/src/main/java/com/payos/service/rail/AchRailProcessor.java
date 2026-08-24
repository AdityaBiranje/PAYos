package com.payos.service.rail;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class AchRailProcessor implements PaymentRailProcessor {

    private static final Logger log = LoggerFactory.getLogger(AchRailProcessor.class);

    @Override
    public PaymentRail getRail() {
        return PaymentRail.ACH;
    }

    @Override
    public RailResult process(Transaction tx) {
        log.info("Queuing Automated Clearing House (ACH) batch transaction {}", tx.getId());
        // ACH is batched and requires T+1 clearing cycle simulation
        return RailResult.pending("ACH batch entry created; queued for clearing cycle");
    }

    @Override
    public Duration settlementTime() {
        return Duration.ofHours(24);
    }

    @Override
    public boolean isWithinCutoff(Instant now) {
        // Standard ACH batch submission window is open
        return true;
    }
}
