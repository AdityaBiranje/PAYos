package com.payos.service.rail;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class RtpRailProcessor implements PaymentRailProcessor {

    private static final Logger log = LoggerFactory.getLogger(RtpRailProcessor.class);

    @Override
    public PaymentRail getRail() {
        return PaymentRail.RTP;
    }

    @Override
    public RailResult process(Transaction tx) {
        log.info("Processing Real-Time Payment (RTP) for transaction {}", tx.getId());
        // RTP settles immediately 24/7/365 within sub-seconds
        return RailResult.settled(Instant.now(), "RTP instant settlement executed synchronously");
    }

    @Override
    public Duration settlementTime() {
        return Duration.ZERO;
    }

    @Override
    public boolean isWithinCutoff(Instant now) {
        // RTP operates 24/7/365 with no cutoff window
        return true;
    }
}
