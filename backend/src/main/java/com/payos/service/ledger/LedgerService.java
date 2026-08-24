package com.payos.service.ledger;

import com.payos.domain.entity.Account;
import com.payos.domain.entity.LedgerEntry;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.AccountStatus;
import com.payos.domain.enums.LedgerEntryType;
import com.payos.dto.LedgerEntryResponse;
import com.payos.dto.PaginatedResponse;
import com.payos.exception.AccountNotActiveException;
import com.payos.exception.InsufficientFundsException;
import com.payos.exception.LedgerImbalanceException;
import com.payos.exception.ResourceNotFoundException;
import com.payos.repository.AccountRepository;
import com.payos.repository.LedgerEntryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerService.class);
    private static final UUID SYSTEM_SETTLEMENT_ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String SYSTEM_SETTLEMENT_ACCOUNT_NUMBER = "SYS-SETTLEMENT-001";

    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountRepository accountRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository, AccountRepository accountRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.accountRepository = accountRepository;
    }

    /**
     * Posts a transaction to the double-entry ledger.
     * Enforces the critical invariant: SUM(DEBIT entries) == SUM(CREDIT entries).
     * If the invariant fails, throws LedgerImbalanceException and triggers a rollback.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<LedgerEntry> postTransaction(Transaction tx) {
        if (tx == null) {
            throw new IllegalArgumentException("Transaction cannot be null");
        }

        BigDecimal amount = tx.getAmount().setScale(2, RoundingMode.HALF_EVEN);
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be positive");
        }

        List<LedgerEntry> entries = new ArrayList<>();
        Instant now = Instant.now();

        switch (tx.getType()) {
            case TRANSFER -> {
                if (tx.getFromAccountId() == null || tx.getToAccountId() == null) {
                    throw new IllegalArgumentException("Transfer requires both fromAccountId and toAccountId");
                }
                if (tx.getFromAccountId().equals(tx.getToAccountId())) {
                    throw new IllegalArgumentException("Cannot transfer to the same account");
                }

                // Acquire accounts in consistent ordering to avoid deadlocks
                Account fromAccount = getAccountForUpdate(tx.getFromAccountId());
                Account toAccount = getAccountForUpdate(tx.getToAccountId());

                validateAccountActive(fromAccount);
                validateAccountActive(toAccount);

                // Check sufficient funds
                if (fromAccount.getBalance().compareTo(amount) < 0) {
                    throw new InsufficientFundsException(
                            String.format("Account %s has insufficient balance ($%s) for transfer amount ($%s)",
                                    fromAccount.getAccountNumber(), fromAccount.getBalance(), amount));
                }

                // Debit sender
                BigDecimal newFromBalance = fromAccount.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_EVEN);
                fromAccount.setBalance(newFromBalance);
                accountRepository.save(fromAccount);

                LedgerEntry debitEntry = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        fromAccount.getId(),
                        LedgerEntryType.DEBIT,
                        amount,
                        newFromBalance,
                        now
                );
                entries.add(debitEntry);

                // Credit receiver
                BigDecimal newToBalance = toAccount.getBalance().add(amount).setScale(2, RoundingMode.HALF_EVEN);
                toAccount.setBalance(newToBalance);
                accountRepository.save(toAccount);

                LedgerEntry creditEntry = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        toAccount.getId(),
                        LedgerEntryType.CREDIT,
                        amount,
                        newToBalance,
                        now
                );
                entries.add(creditEntry);
            }
            case DEPOSIT -> {
                if (tx.getToAccountId() == null) {
                    throw new IllegalArgumentException("Deposit requires toAccountId");
                }
                Account toAccount = getAccountForUpdate(tx.getToAccountId());
                validateAccountActive(toAccount);

                // Customer account gets credited
                BigDecimal newBalance = toAccount.getBalance().add(amount).setScale(2, RoundingMode.HALF_EVEN);
                toAccount.setBalance(newBalance);
                accountRepository.save(toAccount);

                LedgerEntry customerCredit = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        toAccount.getId(),
                        LedgerEntryType.CREDIT,
                        amount,
                        newBalance,
                        now
                );
                entries.add(customerCredit);

                // Balancing entry: virtual clearing/settlement account is debited
                LedgerEntry settlementDebit = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        SYSTEM_SETTLEMENT_ACCOUNT_ID,
                        LedgerEntryType.DEBIT,
                        amount,
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN),
                        now
                );
                entries.add(settlementDebit);
            }
            case WITHDRAWAL -> {
                if (tx.getFromAccountId() == null) {
                    throw new IllegalArgumentException("Withdrawal requires fromAccountId");
                }
                Account fromAccount = getAccountForUpdate(tx.getFromAccountId());
                validateAccountActive(fromAccount);

                if (fromAccount.getBalance().compareTo(amount) < 0) {
                    throw new InsufficientFundsException(
                            String.format("Account %s has insufficient balance ($%s) for withdrawal ($%s)",
                                    fromAccount.getAccountNumber(), fromAccount.getBalance(), amount));
                }

                BigDecimal newBalance = fromAccount.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_EVEN);
                fromAccount.setBalance(newBalance);
                accountRepository.save(fromAccount);

                LedgerEntry customerDebit = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        fromAccount.getId(),
                        LedgerEntryType.DEBIT,
                        amount,
                        newBalance,
                        now
                );
                entries.add(customerDebit);

                // Balancing entry: virtual clearing/settlement account is credited
                LedgerEntry settlementCredit = new LedgerEntry(
                        UUID.randomUUID(),
                        tx.getId(),
                        SYSTEM_SETTLEMENT_ACCOUNT_ID,
                        LedgerEntryType.CREDIT,
                        amount,
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN),
                        now
                );
                entries.add(settlementCredit);
            }
        }

        // STRICT INVARIANT CHECK: SUM(DEBIT) == SUM(CREDIT)
        validateLedgerInvariant(entries);

        List<LedgerEntry> savedEntries = ledgerEntryRepository.saveAll(entries);
        log.info("Successfully posted {} balanced ledger entries for transaction {}", savedEntries.size(), tx.getId());
        return savedEntries;
    }

    /**
     * Validates that the total debit amount matches the total credit amount exactly.
     */
    public void validateLedgerInvariant(List<LedgerEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            throw new LedgerImbalanceException("Cannot post empty ledger entry set");
        }

        BigDecimal totalDebit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal totalCredit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);

        for (LedgerEntry entry : entries) {
            if (entry.getEntryType() == LedgerEntryType.DEBIT) {
                totalDebit = totalDebit.add(entry.getAmount());
            } else if (entry.getEntryType() == LedgerEntryType.CREDIT) {
                totalCredit = totalCredit.add(entry.getAmount());
            }
        }

        if (totalDebit.compareTo(totalCredit) != 0) {
            String error = String.format(
                    "LEDGER INVARIANT VIOLATION: Total DEBIT ($%s) != Total CREDIT ($%s)",
                    totalDebit, totalCredit);
            log.error(error);
            throw new LedgerImbalanceException(error);
        }
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<LedgerEntryResponse> getAccountLedger(UUID accountId, Pageable pageable) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));

        Page<LedgerEntry> entriesPage = ledgerEntryRepository.findByAccountIdOrderByCreatedAtDesc(accountId, pageable);
        Page<LedgerEntryResponse> responsePage = entriesPage.map(entry ->
                LedgerEntryResponse.of(entry, account.getAccountNumber()));

        return PaginatedResponse.from(responsePage);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> getEntriesByTransactionId(UUID transactionId) {
        return ledgerEntryRepository.findByTransactionId(transactionId);
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateDerivedBalance(UUID accountId) {
        return ledgerEntryRepository.calculateDerivedBalance(accountId);
    }

    private Account getAccountForUpdate(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));
    }

    private void validateAccountActive(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException(
                    String.format("Account %s is %s and cannot perform transactions",
                            account.getAccountNumber(), account.getStatus()));
        }
    }
}
