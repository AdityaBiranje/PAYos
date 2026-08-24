package com.payos.service;

import com.payos.domain.entity.Account;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.AccountStatus;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.domain.enums.TransactionType;
import com.payos.dto.AccountRequest;
import com.payos.dto.AccountResponse;
import com.payos.exception.ResourceNotFoundException;
import com.payos.repository.AccountRepository;
import com.payos.repository.TransactionRepository;
import com.payos.service.ledger.LedgerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private final AccountRepository accountRepository;
    private final LedgerService ledgerService;
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository, LedgerService ledgerService, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.ledgerService = ledgerService;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public AccountResponse createAccount(AccountRequest request) {
        String accountNumber = generateUniqueAccountNumber();
        BigDecimal initialBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_EVEN);

        Account account = new Account(
                UUID.randomUUID(),
                accountNumber,
                request.ownerName().trim(),
                request.accountType(),
                request.currency() != null ? request.currency().toUpperCase().trim() : "USD",
                initialBalance,
                AccountStatus.ACTIVE,
                Instant.now()
        );

        Account saved = accountRepository.save(account);
        log.info("Created account {} for {}", saved.getAccountNumber(), saved.getOwnerName());

        // If there is an initial deposit, execute a balanced initial deposit transaction
        if (request.initialDeposit() != null && request.initialDeposit().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal depositAmount = request.initialDeposit().setScale(2, RoundingMode.HALF_EVEN);
            Transaction initDepositTx = new Transaction(
                    UUID.randomUUID(),
                    "INIT-DEP-" + UUID.randomUUID().toString().substring(0, 8),
                    null,
                    saved.getId(),
                    depositAmount,
                    saved.getCurrency(),
                    PaymentRail.RTP,
                    TransactionStatus.SETTLED,
                    TransactionType.DEPOSIT,
                    Instant.now(),
                    Instant.now(),
                    null
            );
            Transaction savedTx = transactionRepository.save(initDepositTx);
            ledgerService.postTransaction(savedTx);
            saved = accountRepository.findById(saved.getId()).orElse(saved);
        }

        return AccountResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(UUID id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + id));
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccountByNumber(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with account number: " + accountNumber));
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAllAccounts() {
        return accountRepository.findAll().stream()
                .map(AccountResponse::from)
                .toList();
    }

    private String generateUniqueAccountNumber() {
        Random random = new Random();
        String candidate;
        do {
            int digits = 100000 + random.nextInt(900000);
            candidate = "ACC-" + digits;
        } while (accountRepository.existsByAccountNumber(candidate));
        return candidate;
    }
}
