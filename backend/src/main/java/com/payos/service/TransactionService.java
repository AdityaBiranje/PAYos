package com.payos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payos.domain.entity.Account;
import com.payos.domain.entity.IdempotencyRecord;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.domain.enums.TransactionType;
import com.payos.dto.CreateTransactionRequest;
import com.payos.dto.TransactionResponse;
import com.payos.exception.InsufficientFundsException;
import com.payos.exception.InvalidTransactionException;
import com.payos.exception.ResourceNotFoundException;
import com.payos.repository.AccountRepository;
import com.payos.repository.TransactionRepository;
import com.payos.service.ledger.LedgerService;
import com.payos.service.rail.PaymentRailProcessor;
import com.payos.service.rail.PaymentRailRouter;
import com.payos.service.rail.RailResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final LedgerService ledgerService;
    private final PaymentRailRouter paymentRailRouter;
    private final IdempotencyService idempotencyService;
    private final AnomalyDetectionService anomalyDetectionService;
    private final ObjectMapper objectMapper;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            LedgerService ledgerService,
            PaymentRailRouter paymentRailRouter,
            IdempotencyService idempotencyService,
            AnomalyDetectionService anomalyDetectionService,
            ObjectMapper objectMapper) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.ledgerService = ledgerService;
        this.paymentRailRouter = paymentRailRouter;
        this.idempotencyService = idempotencyService;
        this.anomalyDetectionService = anomalyDetectionService;
        this.objectMapper = objectMapper;
    }

    /**
     * Initiates a payment transaction across specified payment rails with strict idempotency and double-entry ledgering.
     */
    @Transactional
    public TransactionResponse initiateTransaction(CreateTransactionRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidTransactionException("Idempotency-Key header is strictly required for transaction creation");
        }

        String requestHash = idempotencyService.computeRequestHash(request);

        // 1. Idempotency Check
        Optional<IdempotencyRecord> cached = idempotencyService.checkIdempotency(idempotencyKey, requestHash);
        if (cached.isPresent()) {
            try {
                return objectMapper.readValue(cached.get().getResponseBody(), TransactionResponse.class);
            } catch (Exception e) {
                log.error("Failed to deserialize cached response for key {}: {}", idempotencyKey, e.getMessage());
            }
        }

        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_EVEN);
        TransactionType txType = request.type() != null ? request.type() : TransactionType.TRANSFER;

        // 2. Validate Accounts
        Account fromAccount = null;
        Account toAccount = null;

        if (request.fromAccountId() != null) {
            fromAccount = accountRepository.findById(request.fromAccountId())
                    .orElseThrow(() -> new ResourceNotFoundException("Origin account not found: " + request.fromAccountId()));
        }

        if (request.toAccountId() != null) {
            toAccount = accountRepository.findById(request.toAccountId())
                    .orElseThrow(() -> new ResourceNotFoundException("Destination account not found: " + request.toAccountId()));
        }

        if (txType == TransactionType.TRANSFER) {
            if (fromAccount == null || toAccount == null) {
                throw new InvalidTransactionException("Transfer requires both fromAccountId and toAccountId");
            }
            if (fromAccount.getId().equals(toAccount.getId())) {
                throw new InvalidTransactionException("Cannot transfer funds to the same account");
            }
            if (!fromAccount.getCurrency().equalsIgnoreCase(toAccount.getCurrency())) {
                throw new InvalidTransactionException(
                        String.format("Currency mismatch: origin is %s, destination is %s",
                                fromAccount.getCurrency(), toAccount.getCurrency()));
            }
            if (fromAccount.getBalance().compareTo(amount) < 0) {
                throw new InsufficientFundsException(
                        String.format("Account %s balance ($%s) is insufficient for transaction amount ($%s)",
                                fromAccount.getAccountNumber(), fromAccount.getBalance(), amount));
            }
        }

        String currency = request.currency() != null ? request.currency().toUpperCase().trim() :
                (fromAccount != null ? fromAccount.getCurrency() : (toAccount != null ? toAccount.getCurrency() : "USD"));

        // 3. Create Transaction Record
        Transaction tx = new Transaction(
                UUID.randomUUID(),
                idempotencyKey,
                request.fromAccountId(),
                request.toAccountId(),
                amount,
                currency,
                request.rail(),
                TransactionStatus.PENDING,
                txType,
                Instant.now(),
                null,
                null
        );

        // 4. Execute Rail Strategy
        PaymentRailProcessor railProcessor = paymentRailRouter.getProcessor(request.rail());
        RailResult railResult = railProcessor.process(tx);

        if (railResult.status() == TransactionStatus.SETTLED) {
            tx.setStatus(TransactionStatus.SETTLED);
            tx.setSettledAt(railResult.settledAt() != null ? railResult.settledAt() : Instant.now());
            Transaction savedTx = transactionRepository.save(tx);

            // Post to double-entry ledger immediately
            ledgerService.postTransaction(savedTx);
        } else {
            tx.setStatus(railResult.status());
            tx = transactionRepository.save(tx);
        }

        // 5. Evaluate Compliance & Anomaly Rules
        try {
            anomalyDetectionService.evaluateTransaction(tx);
        } catch (Exception e) {
            log.error("Anomaly rule evaluation failed: {}", e.getMessage());
        }

        // 6. Build and Cache Response
        String fromNum = fromAccount != null ? fromAccount.getAccountNumber() : null;
        String toNum = toAccount != null ? toAccount.getAccountNumber() : null;
        TransactionResponse response = TransactionResponse.of(tx, fromNum, toNum);

        idempotencyService.recordSuccess(idempotencyKey, requestHash, 201, response);
        return response;
    }

    /**
     * Settles batched pending ACH transactions.
     */
    @Transactional
    public List<UUID> settlePendingAchBatch() {
        List<Transaction> pendingAch = transactionRepository.findByStatusAndRail(TransactionStatus.PENDING, PaymentRail.ACH);
        List<UUID> settledIds = new ArrayList<>();
        Instant now = Instant.now();

        for (Transaction tx : pendingAch) {
            try {
                ledgerService.postTransaction(tx);
                tx.setStatus(TransactionStatus.SETTLED);
                tx.setSettledAt(now);
                transactionRepository.save(tx);
                settledIds.add(tx.getId());
                log.info("Batch settled ACH transaction {}", tx.getId());
            } catch (Exception e) {
                log.error("Failed to batch-settle ACH transaction {}: {}", tx.getId(), e.getMessage());
                tx.setStatus(TransactionStatus.FAILED);
                tx.setFailureReason(e.getMessage());
                transactionRepository.save(tx);
            }
        }
        return settledIds;
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(UUID id) {
        Transaction tx = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found with ID: " + id));
        String fromNum = tx.getFromAccountId() != null ?
                accountRepository.findById(tx.getFromAccountId()).map(Account::getAccountNumber).orElse(null) : null;
        String toNum = tx.getToAccountId() != null ?
                accountRepository.findById(tx.getToAccountId()).map(Account::getAccountNumber).orElse(null) : null;
        return TransactionResponse.of(tx, fromNum, toNum);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> searchTransactions(
            PaymentRail rail,
            TransactionStatus status,
            UUID accountId,
            Instant fromDate,
            Instant toDate,
            BigDecimal minAmount,
            BigDecimal maxAmount) {

        List<Transaction> list = transactionRepository.searchTransactions(
                rail, status, accountId, fromDate, toDate, minAmount, maxAmount);

        Map<UUID, String> accountNumMap = new HashMap<>();
        return list.stream().map(tx -> {
            String fromNum = tx.getFromAccountId() != null ?
                    accountNumMap.computeIfAbsent(tx.getFromAccountId(), id ->
                            accountRepository.findById(id).map(Account::getAccountNumber).orElse(null)) : null;
            String toNum = tx.getToAccountId() != null ?
                    accountNumMap.computeIfAbsent(tx.getToAccountId(), id ->
                            accountRepository.findById(id).map(Account::getAccountNumber).orElse(null)) : null;
            return TransactionResponse.of(tx, fromNum, toNum);
        }).toList();
    }
}
