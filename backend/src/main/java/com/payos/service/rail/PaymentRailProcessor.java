package com.payos.service.rail;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import java.time.Duration;
import java.time.Instant;

public interface PaymentRailProcessor {

    PaymentRail getRail();

    RailResult process(Transaction tx);

    Duration settlementTime();

    boolean isWithinCutoff(Instant now);
}
