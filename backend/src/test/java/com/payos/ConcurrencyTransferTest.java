package com.payos;

import com.payos.domain.entity.Account;
import com.payos.domain.enums.AccountStatus;
import com.payos.domain.enums.AccountType;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionType;
import com.payos.dto.CreateTransactionRequest;
import com.payos.repository.AccountRepository;
import com.payos.repository.LedgerEntryRepository;
import com.payos.service.TransactionService;
import com.payos.service.ledger.LedgerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyTransferTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private LedgerService ledgerService;

    @Test
    @DisplayName("Concurrent transfers against the same account must maintain strict balance invariant without race conditions")
    void testConcurrentTransfersBalanceSafety() throws InterruptedException {
        // Arrange
        UUID senderId = UUID.randomUUID();
        UUID receiverId = UUID.randomUUID();

        BigDecimal initialSenderBalance = new BigDecimal("1000.00").setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal initialReceiverBalance = new BigDecimal("0.00").setScale(2, RoundingMode.HALF_EVEN);

        Account sender = new Account(
                senderId, "ACC-CONCUR-1", "Concurrent Sender", AccountType.CHECKING,
                "USD", initialSenderBalance, AccountStatus.ACTIVE, Instant.now()
        );
        Account receiver = new Account(
                receiverId, "ACC-CONCUR-2", "Concurrent Receiver", AccountType.CHECKING,
                "USD", initialReceiverBalance, AccountStatus.ACTIVE, Instant.now()
        );

        accountRepository.save(sender);
        accountRepository.save(receiver);

        int numberOfThreads = 10;
        BigDecimal transferAmount = new BigDecimal("25.00").setScale(2, RoundingMode.HALF_EVEN);

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(numberOfThreads);

        AtomicInteger successfulTransfers = new AtomicInteger(0);
        AtomicInteger failedTransfers = new AtomicInteger(0);

        // Act: Launch 10 simultaneous transfer threads
        for (int i = 0; i < numberOfThreads; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    startLatch.await(); // wait for synchronized blast
                    CreateTransactionRequest req = new CreateTransactionRequest(
                            senderId, receiverId, transferAmount, "USD",
                            PaymentRail.RTP, TransactionType.TRANSFER
                    );
                    String idempotencyKey = "CONCUR-KEY-" + UUID.randomUUID();
                    transactionService.initiateTransaction(req, idempotencyKey);
                    successfulTransfers.incrementAndGet();
                } catch (Exception e) {
                    failedTransfers.incrementAndGet();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        // Fire all threads simultaneously
        startLatch.countDown();
        boolean completed = endLatch.await(15, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();

        // Refresh account states from DB
        Account updatedSender = accountRepository.findById(senderId).orElseThrow();
        Account updatedReceiver = accountRepository.findById(receiverId).orElseThrow();

        // Assert: Mathematical balance invariant
        BigDecimal totalTransferred = transferAmount.multiply(BigDecimal.valueOf(successfulTransfers.get())).setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal expectedSenderBalance = initialSenderBalance.subtract(totalTransferred).setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal expectedReceiverBalance = initialReceiverBalance.add(totalTransferred).setScale(2, RoundingMode.HALF_EVEN);

        assertThat(updatedSender.getBalance())
                .as("Sender balance after concurrent transfers")
                .isEqualByComparingTo(expectedSenderBalance);

        assertThat(updatedReceiver.getBalance())
                .as("Receiver balance after concurrent transfers")
                .isEqualByComparingTo(expectedReceiverBalance);

        // Assert: Derived ledger balances match account balances exactly
        BigDecimal derivedSender = ledgerService.calculateDerivedBalance(senderId);
        BigDecimal derivedReceiver = ledgerService.calculateDerivedBalance(receiverId);

        assertThat(derivedSender.abs()).isEqualByComparingTo(totalTransferred);
        assertThat(derivedReceiver).isEqualByComparingTo(totalTransferred);
    }
}
