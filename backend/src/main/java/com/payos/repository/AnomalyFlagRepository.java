package com.payos.repository;

import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.enums.AnomalyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AnomalyFlagRepository extends JpaRepository<AnomalyFlag, UUID> {

    List<AnomalyFlag> findByStatusOrderByCreatedAtDesc(AnomalyStatus status);

    List<AnomalyFlag> findAllByOrderByCreatedAtDesc();

    List<AnomalyFlag> findByTransactionId(UUID transactionId);

    boolean existsByTransactionId(UUID transactionId);
}
