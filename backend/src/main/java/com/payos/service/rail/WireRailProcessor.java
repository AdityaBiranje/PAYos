package com.payos.service.rail;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.*;

@Component
public class WireRailProcessor implements PaymentRailProcessor {

    private static final Logger log = LoggerFactory.getLogger(WireRailProcessor.class);

    private final int cutoffHour;
    private final ZoneId fedwireZone;

    public WireRailProcessor(
            @Value("${payos.rail.wire.cutoff-hour:17}") int cutoffHour,
            @Value("${payos.rail.wire.timezone:America/New_York}") String timezone) {
        this.cutoffHour = cutoffHour;
        this.fedwireZone = ZoneId.of(timezone);
    }

    @Override
    public PaymentRail getRail() {
        return PaymentRail.WIRE;
    }

    @Override
    public RailResult process(Transaction tx) {
        Instant now = Instant.now();
        boolean withinCutoff = isWithinCutoff(now);

        if (withinCutoff) {
            log.info("Processing Wire Transfer {} within same-day cutoff window", tx.getId());
            return RailResult.settled(now, "Fedwire same-day transfer settled successfully");
        } else {
            log.info("Processing Wire Transfer {} after cutoff window - queued for next business day", tx.getId());
            return RailResult.processing(String.format("Submitted after %02d:00 cutoff; scheduled for next business day settlement", cutoffHour));
        }
    }

    @Override
    public Duration settlementTime() {
        Instant now = Instant.now();
        return isWithinCutoff(now) ? Duration.ofMinutes(15) : Duration.ofHours(18);
    }

    @Override
    public boolean isWithinCutoff(Instant now) {
        ZonedDateTime zdt = now.atZone(fedwireZone);
        DayOfWeek day = zdt.getDayOfWeek();
        // Fedwire operates Monday to Friday before cutoff hour
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return false;
        }
        return zdt.getHour() < cutoffHour;
    }
}
