package com.payos.service.rail;

import com.payos.domain.enums.TransactionStatus;
import java.time.Instant;

public record RailResult(
        TransactionStatus status,
        Instant settledAt,
        String note,
        boolean requiresBatchSettlement
) {
    public static RailResult settled(Instant settledAt, String note) {
        return new RailResult(TransactionStatus.SETTLED, settledAt, note, false);
    }

    public static RailResult pending(String note) {
        return new RailResult(TransactionStatus.PENDING, null, note, true);
    }

    public static RailResult processing(String note) {
        return new RailResult(TransactionStatus.PROCESSING, null, note, false);
    }
}
