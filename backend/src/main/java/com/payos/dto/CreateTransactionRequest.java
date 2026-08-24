package com.payos.dto;

import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransactionRequest(
        UUID fromAccountId,
        UUID toAccountId,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        String currency,

        @NotNull(message = "Payment rail is required")
        PaymentRail rail,

        TransactionType type
) {
}
