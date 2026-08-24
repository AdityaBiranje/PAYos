package com.payos.domain.entity;

import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.domain.enums.TransactionType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_transaction_request_key", columnList = "requestKey", unique = true),
    @Index(name = "idx_transaction_from_account", columnList = "fromAccountId"),
    @Index(name = "idx_transaction_to_account", columnList = "toAccountId"),
    @Index(name = "idx_transaction_status", columnList = "status"),
    @Index(name = "idx_transaction_rail", columnList = "rail"),
    @Index(name = "idx_transaction_created_at", columnList = "createdAt")
})
public class Transaction {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 128)
    private String requestKey;

    @Column
    private UUID fromAccountId;

    @Column
    private UUID toAccountId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentRail rail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column
    private Instant settledAt;

    @Column(length = 500)
    private String failureReason;

    public Transaction() {
    }

    public Transaction(UUID id, String requestKey, UUID fromAccountId, UUID toAccountId,
                       BigDecimal amount, String currency, PaymentRail rail,
                       TransactionStatus status, TransactionType type,
                       Instant createdAt, Instant settledAt, String failureReason) {
        this.id = id != null ? id : UUID.randomUUID();
        this.requestKey = requestKey;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount != null ? amount.setScale(2, RoundingMode.HALF_EVEN) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);
        this.currency = currency != null ? currency : "USD";
        this.rail = rail;
        this.status = status != null ? status : TransactionStatus.PENDING;
        this.type = type != null ? type : TransactionType.TRANSFER;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.settledAt = settledAt;
        this.failureReason = failureReason;
    }

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.currency == null) {
            this.currency = "USD";
        }
        if (this.amount != null) {
            this.amount = this.amount.setScale(2, RoundingMode.HALF_EVEN);
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = TransactionStatus.PENDING;
        }
        if (this.type == null) {
            this.type = TransactionType.TRANSFER;
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getRequestKey() {
        return requestKey;
    }

    public void setRequestKey(String requestKey) {
        this.requestKey = requestKey;
    }

    public UUID getFromAccountId() {
        return fromAccountId;
    }

    public void setFromAccountId(UUID fromAccountId) {
        this.fromAccountId = fromAccountId;
    }

    public UUID getToAccountId() {
        return toAccountId;
    }

    public void setToAccountId(UUID toAccountId) {
        this.toAccountId = toAccountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount != null ? amount.setScale(2, RoundingMode.HALF_EVEN) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public PaymentRail getRail() {
        return rail;
    }

    public void setRail(PaymentRail rail) {
        this.rail = rail;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public void setStatus(TransactionStatus status) {
        this.status = status;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getSettledAt() {
        return settledAt;
    }

    public void setSettledAt(Instant settledAt) {
        this.settledAt = settledAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }
}
