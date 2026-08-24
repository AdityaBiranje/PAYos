package com.payos.domain.entity;

import com.payos.domain.enums.AnomalyFlagType;
import com.payos.domain.enums.AnomalySeverity;
import com.payos.domain.enums.AnomalyStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "anomaly_flags", indexes = {
    @Index(name = "idx_anomaly_tx", columnList = "transactionId"),
    @Index(name = "idx_anomaly_status", columnList = "status"),
    @Index(name = "idx_anomaly_severity", columnList = "severity"),
    @Index(name = "idx_anomaly_created_at", columnList = "createdAt")
})
public class AnomalyFlag {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID transactionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AnomalyFlagType flagType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnomalySeverity severity;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnomalyStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public AnomalyFlag() {
    }

    public AnomalyFlag(UUID id, UUID transactionId, AnomalyFlagType flagType,
                       AnomalySeverity severity, String reason,
                       AnomalyStatus status, Instant createdAt) {
        this.id = id != null ? id : UUID.randomUUID();
        this.transactionId = transactionId;
        this.flagType = flagType;
        this.severity = severity != null ? severity : AnomalySeverity.MEDIUM;
        this.reason = reason;
        this.status = status != null ? status : AnomalyStatus.OPEN;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.severity == null) {
            this.severity = AnomalySeverity.MEDIUM;
        }
        if (this.status == null) {
            this.status = AnomalyStatus.OPEN;
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(UUID transactionId) {
        this.transactionId = transactionId;
    }

    public AnomalyFlagType getFlagType() {
        return flagType;
    }

    public void setFlagType(AnomalyFlagType flagType) {
        this.flagType = flagType;
    }

    public AnomalySeverity getSeverity() {
        return severity;
    }

    public void setSeverity(AnomalySeverity severity) {
        this.severity = severity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public AnomalyStatus getStatus() {
        return status;
    }

    public void setStatus(AnomalyStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
