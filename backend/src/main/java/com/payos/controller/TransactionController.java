package com.payos.controller;

import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.dto.CreateTransactionRequest;
import com.payos.dto.TransactionResponse;
import com.payos.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
@Tag(name = "Transactions", description = "Multi-rail payment initiation, idempotency caching, and transaction search")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @Operation(summary = "Initiate a payment transaction",
               description = "Routes transfer over specified payment rail (ACH, RTP, WIRE) with strict double-entry ledgering and idempotency caching")
    public ResponseEntity<TransactionResponse> initiateTransaction(
            @Valid @RequestBody CreateTransactionRequest request,
            @Parameter(description = "Unique client-supplied idempotency key (UUID or custom string)", required = true)
            @RequestHeader(value = "Idempotency-Key") String idempotencyKey) {

        TransactionResponse response = transactionService.initiateTransaction(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get transaction details", description = "Retrieves status, settlement timestamp, and rail metadata for a transaction")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.getTransaction(id));
    }

    @GetMapping
    @Operation(summary = "Filter and search transactions", description = "Filter transactions by rail, status, account, amount, or date range")
    public ResponseEntity<List<TransactionResponse>> searchTransactions(
            @RequestParam(required = false) PaymentRail rail,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount) {

        return ResponseEntity.ok(transactionService.searchTransactions(
                rail, status, accountId, fromDate, toDate, minAmount, maxAmount));
    }

    @PostMapping("/batch/settle-ach")
    @Operation(summary = "Trigger ACH batch settlement", description = "Manually triggers the clearing of all pending ACH batch transactions")
    public ResponseEntity<List<UUID>> triggerAchBatchSettlement() {
        List<UUID> settledIds = transactionService.settlePendingAchBatch();
        return ResponseEntity.ok(settledIds);
    }
}
