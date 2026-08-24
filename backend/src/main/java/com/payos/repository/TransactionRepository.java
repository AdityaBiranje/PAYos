package com.payos.repository;

import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByRequestKey(String requestKey);

    List<Transaction> findByStatusAndRail(TransactionStatus status, PaymentRail rail);

    @Query("SELECT t FROM Transaction t WHERE " +
            "(:rail IS NULL OR t.rail = :rail) AND " +
            "(:status IS NULL OR t.status = :status) AND " +
            "(:accountId IS NULL OR t.fromAccountId = :accountId OR t.toAccountId = :accountId) AND " +
            "(:fromDate IS NULL OR t.createdAt >= :fromDate) AND " +
            "(:toDate IS NULL OR t.createdAt <= :toDate) AND " +
            "(:minAmount IS NULL OR t.amount >= :minAmount) AND " +
            "(:maxAmount IS NULL OR t.amount <= :maxAmount) " +
            "ORDER BY t.createdAt DESC")
    List<Transaction> searchTransactions(
            @Param("rail") PaymentRail rail,
            @Param("status") TransactionStatus status,
            @Param("accountId") UUID accountId,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount);

    @Query("SELECT t FROM Transaction t WHERE " +
            "(t.fromAccountId = :accountId OR t.toAccountId = :accountId) AND " +
            "t.createdAt >= :since ORDER BY t.createdAt ASC")
    List<Transaction> findRecentByAccount(@Param("accountId") UUID accountId, @Param("since") Instant since);

    List<Transaction> findTop50ByOrderByCreatedAtDesc();
}
