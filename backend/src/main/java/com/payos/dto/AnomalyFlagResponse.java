package com.payos.dto;

import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.enums.AnomalyFlagType;
import com.payos.domain.enums.AnomalySeverity;
import com.payos.domain.enums.AnomalyStatus;
import java.time.Instant;
import java.util.UUID;

public record AnomalyFlagResponse(
        UUID id,
        UUID transactionId,
        AnomalyFlagType flagType,
        AnomalySeverity severity,
        String reason,
        AnomalyStatus status,
        Instant createdAt
) {
    public static AnomalyFlagResponse from(AnomalyFlag flag) {
        return new AnomalyFlagResponse(
                flag.getId(),
                flag.getTransactionId(),
                flag.getFlagType(),
                flag.getSeverity(),
                flag.getReason(),
                flag.getStatus(),
                flag.getCreatedAt()
        );
    }
}
