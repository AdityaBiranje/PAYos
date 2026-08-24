package com.payos.dto;

import com.payos.domain.entity.LedgerEntry;
import com.payos.domain.enums.LedgerEntryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID id,
        UUID transactionId,
        UUID accountId,
        String accountNumber,
        LedgerEntryType entryType,
        BigDecimal amount,
        BigDecimal runningBalance,
        Instant createdAt
) {
    public static LedgerEntryResponse of(LedgerEntry entry, String accountNumber) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransactionId(),
                entry.getAccountId(),
                accountNumber,
                entry.getEntryType(),
                entry.getAmount(),
                entry.getRunningBalance(),
                entry.getCreatedAt()
        );
    }
}
