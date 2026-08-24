package com.payos.repository;

import com.payos.domain.entity.AgentInteractionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AgentInteractionLogRepository extends JpaRepository<AgentInteractionLog, UUID> {

    List<AgentInteractionLog> findTop20ByOrderByCreatedAtDesc();
}
