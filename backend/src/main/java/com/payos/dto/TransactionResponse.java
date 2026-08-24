package com.payos.dto;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.domain.enums.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String requestKey,
        UUID fromAccountId,
        String fromAccountNumber,
        UUID toAccountId,
        String toAccountNumber,
        BigDecimal amount,
        String currency,
        PaymentRail rail,
        TransactionStatus status,
        TransactionType type,
        Instant createdAt,
        Instant settledAt,
        String failureReason
) {
    public static TransactionResponse of(Transaction tx, String fromAccountNumber, String toAccountNumber) {
        return new TransactionResponse(
                tx.getId(),
                tx.getRequestKey(),
                tx.getFromAccountId(),
                fromAccountNumber,
                tx.getToAccountId(),
                toAccountNumber,
                tx.getAmount(),
                tx.getCurrency(),
                tx.getRail(),
                tx.getStatus(),
                tx.getType(),
                tx.getCreatedAt(),
                tx.getSettledAt(),
                tx.getFailureReason()
        );
    }
}
