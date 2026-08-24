package com.payos.service.agent;

import com.payos.domain.entity.Account;
import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.entity.LedgerEntry;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.dto.AccountResponse;
import com.payos.dto.AnomalyFlagResponse;
import com.payos.dto.TransactionResponse;
import com.payos.exception.ResourceNotFoundException;
import com.payos.repository.AccountRepository;
import com.payos.repository.AnomalyFlagRepository;
import com.payos.repository.LedgerEntryRepository;
import com.payos.repository.TransactionRepository;
import com.payos.service.AnomalyDetectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Component
public class AgentTools {

    private static final Logger log = LoggerFactory.getLogger(AgentTools.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AnomalyFlagRepository anomalyFlagRepository;
    private final AnomalyDetectionService anomalyDetectionService;

    public AgentTools(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AnomalyFlagRepository anomalyFlagRepository,
            AnomalyDetectionService anomalyDetectionService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.anomalyFlagRepository = anomalyFlagRepository;
        this.anomalyDetectionService = anomalyDetectionService;
    }

    /**
     * Tool 1: getAccountBalance
     * Retrieves the live balance, currency, and account status for a given account ID or account number.
     */
    public Map<String, Object> getAccountBalance(String identifier) {
        log.info("Agent tool executed: getAccountBalance for {}", identifier);
        Account account = findAccountByIdentifier(identifier);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("accountId", account.getId().toString());
        result.put("accountNumber", account.getAccountNumber());
        result.put("ownerName", account.getOwnerName());
        result.put("balance", account.getBalance().toString());
        result.put("currency", account.getCurrency());
        result.put("accountType", account.getAccountType().name());
        result.put("status", account.getStatus().name());
        return result;
    }

    /**
     * Tool 2: searchTransactions
     * Searches transactions with multi-dimensional filtering.
     */
    public List<Map<String, Object>> searchTransactions(
            Instant fromDate,
            Instant toDate,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String accountIdentifier,
            PaymentRail rail,
            TransactionStatus status) {

        log.info("Agent tool executed: searchTransactions (rail={}, status={}, account={})", rail, status, accountIdentifier);
        UUID accountId = null;
        if (accountIdentifier != null && !accountIdentifier.isBlank()) {
            try {
                Account acc = findAccountByIdentifier(accountIdentifier);
                accountId = acc.getId();
            } catch (Exception e) {
                log.warn("Could not resolve account identifier: {}", accountIdentifier);
            }
        }

        List<Transaction> txList = transactionRepository.searchTransactions(
                rail, status, accountId, fromDate, toDate, minAmount, maxAmount);

        List<Map<String, Object>> results = new ArrayList<>();
        for (Transaction tx : txList) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", tx.getId().toString());
            m.put("requestKey", tx.getRequestKey());
            m.put("fromAccountId", tx.getFromAccountId() != null ? tx.getFromAccountId().toString() : null);
            m.put("toAccountId", tx.getToAccountId() != null ? tx.getToAccountId().toString() : null);
            m.put("amount", tx.getAmount().toString());
            m.put("currency", tx.getCurrency());
            m.put("rail", tx.getRail().name());
            m.put("status", tx.getStatus().name());
            m.put("createdAt", tx.getCreatedAt().toString());
            m.put("settledAt", tx.getSettledAt() != null ? tx.getSettledAt().toString() : null);
            results.add(m);
        }
        return results;
    }

    /**
     * Tool 3: detectAnomalies
     * Runs rule engine over the specified account and lookback window.
     */
    public List<Map<String, Object>> detectAnomalies(String accountIdentifier, int lookbackHours) {
        log.info("Agent tool executed: detectAnomalies for {} with lookback {} hours", accountIdentifier, lookbackHours);
        Account account = findAccountByIdentifier(accountIdentifier);

        List<AnomalyFlag> flags = anomalyDetectionService.scanAccount(account.getId(), lookbackHours > 0 ? lookbackHours : 24);
        List<Map<String, Object>> results = new ArrayList<>();

        for (AnomalyFlag f : flags) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", f.getId().toString());
            m.put("transactionId", f.getTransactionId().toString());
            m.put("flagType", f.getFlagType().name());
            m.put("severity", f.getSeverity().name());
            m.put("reason", f.getReason());
            m.put("status", f.getStatus().name());
            m.put("createdAt", f.getCreatedAt().toString());
            results.add(m);
        }
        return results;
    }

    /**
     * Tool 4: draftComplianceNote
     * Generates a grounded compliance memorandum strictly referencing verified transaction and ledger details.
     */
    public Map<String, Object> draftComplianceNote(UUID transactionId) {
        log.info("Agent tool executed: draftComplianceNote for transaction {}", transactionId);
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + transactionId));

        List<LedgerEntry> entries = ledgerEntryRepository.findByTransactionId(transactionId);
        List<AnomalyFlag> flags = anomalyFlagRepository.findByTransactionId(transactionId);

        String fromAccountOwner = tx.getFromAccountId() != null ?
                accountRepository.findById(tx.getFromAccountId()).map(Account::getOwnerName).orElse("External Sender") : "System";
        String toAccountOwner = tx.getToAccountId() != null ?
                accountRepository.findById(tx.getToAccountId()).map(Account::getOwnerName).orElse("External Receiver") : "System";

        StringBuilder memo = new StringBuilder();
        memo.append("=== BSA/AML COMPLIANCE MEMORANDUM ===\n\n");
        memo.append(String.format("TRANSACTION ID: %s\n", tx.getId()));
        memo.append(String.format("IDEMPOTENCY KEY: %s\n", tx.getRequestKey()));
        memo.append(String.format("PAYMENT RAIL: %s | STATUS: %s\n", tx.getRail(), tx.getStatus()));
        memo.append(String.format("AMOUNT: %s %s\n", tx.getAmount(), tx.getCurrency()));
        memo.append(String.format("ORIGINATING PARTY: %s (%s)\n", fromAccountOwner, tx.getFromAccountId()));
        memo.append(String.format("BENEFICIARY PARTY: %s (%s)\n", toAccountOwner, tx.getToAccountId()));
        memo.append(String.format("TIMESTAMP: %s\n\n", tx.getCreatedAt()));

        memo.append("--- DOUBLE-ENTRY LEDGER POSTINGS ---\n");
        if (entries.isEmpty()) {
            memo.append("No ledger entries recorded (Transaction has not settled).\n");
        } else {
            for (LedgerEntry e : entries) {
                memo.append(String.format("• Entry %s: %s of %s %s (Account: %s, Running Bal: $%s)\n",
                        e.getId(), e.getEntryType(), e.getAmount(), tx.getCurrency(), e.getAccountId(), e.getRunningBalance()));
            }
        }
        memo.append("\n");

        memo.append("--- RISK & COMPLIANCE FINDINGS ---\n");
        if (flags.isEmpty()) {
            memo.append("No active anomaly flags triggered. Transaction conforms to normal operational thresholds.\n");
        } else {
            for (AnomalyFlag flag : flags) {
                memo.append(String.format("• [SEVERITY: %s] Rule: %s\n  Reason: %s\n  Flag Status: %s (Created: %s)\n",
                        flag.getSeverity(), flag.getFlagType(), flag.getReason(), flag.getStatus(), flag.getCreatedAt()));
            }
        }

        memo.append("\nRECOMMENDED ACTION:\n");
        if (flags.stream().anyMatch(f -> f.getSeverity().name().equals("HIGH"))) {
            memo.append("High-risk indicators observed. Recommend escalation to AML Compliance Officer and temporary hold on subsequent outbound wires.\n");
        } else if (!flags.isEmpty()) {
            memo.append("Medium risk detected. Logged for standard compliance review within 48 business hours.\n");
        } else {
            memo.append("Standard clearance approved. No additional audit required.\n");
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("transactionId", tx.getId().toString());
        response.put("complianceNote", memo.toString());
        response.put("anomalyCount", flags.size());
        response.put("ledgerEntryCount", entries.size());
        return response;
    }

    private Account findAccountByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Account identifier cannot be blank");
        }
        try {
            UUID id = UUID.fromString(identifier.trim());
            return accountRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + identifier));
        } catch (IllegalArgumentException e) {
            return accountRepository.findByAccountNumber(identifier.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + identifier));
        }
    }
}
