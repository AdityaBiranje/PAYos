package com.payos.domain.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agent_interaction_logs", indexes = {
    @Index(name = "idx_agent_log_created_at", columnList = "createdAt")
})
public class AgentInteractionLog {

    @Id
    private UUID id;

    @Column(nullable = false, length = 2000)
    private String query;

    @Column(columnDefinition = "TEXT")
    private String toolsInvoked;

    @Column(columnDefinition = "TEXT")
    private String response;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public AgentInteractionLog() {
    }

    public AgentInteractionLog(UUID id, String query, String toolsInvoked, String response, Instant createdAt) {
        this.id = id != null ? id : UUID.randomUUID();
        this.query = query;
        this.toolsInvoked = toolsInvoked;
        this.response = response;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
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

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getToolsInvoked() {
        return toolsInvoked;
    }

    public void setToolsInvoked(String toolsInvoked) {
        this.toolsInvoked = toolsInvoked;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
