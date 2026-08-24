package com.payos.service.ledger;

import com.payos.domain.entity.Account;
import com.payos.domain.entity.LedgerEntry;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.*;
import com.payos.exception.InsufficientFundsException;
import com.payos.exception.LedgerImbalanceException;
import com.payos.repository.AccountRepository;
import com.payos.repository.LedgerEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LedgerServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private LedgerService ledgerService;

    private Account senderAccount;
    private Account receiverAccount;
    private UUID senderId;
    private UUID receiverId;

    @BeforeEach
    void setUp() {
        senderId = UUID.randomUUID();
        receiverId = UUID.randomUUID();

        senderAccount = new Account(
                senderId,
                "ACC-10001",
                "Alice Sender",
                AccountType.CHECKING,
                "USD",
                new BigDecimal("1000.00"),
                AccountStatus.ACTIVE,
                Instant.now()
        );

        receiverAccount = new Account(
                receiverId,
                "ACC-10002",
                "Bob Receiver",
                AccountType.CHECKING,
                "USD",
                new BigDecimal("500.00"),
                AccountStatus.ACTIVE,
                Instant.now()
        );
    }

    @Test
    @DisplayName("Should post balanced transfer with exactly equal DEBIT and CREDIT ledger entries")
    void testPostTransaction_BalancedTransfer_Success() {
        // Arrange
        Transaction tx = new Transaction(
                UUID.randomUUID(),
                "REQ-001",
                senderId,
                receiverId,
                new BigDecimal("250.50"),
                "USD",
                PaymentRail.RTP,
                TransactionStatus.SETTLED,
                TransactionType.TRANSFER,
                Instant.now(),
                Instant.now(),
                null
        );

        when(accountRepository.findById(senderId)).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findById(receiverId)).thenReturn(Optional.of(receiverAccount));
        when(ledgerEntryRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        List<LedgerEntry> entries = ledgerService.postTransaction(tx);

        // Assert
        assertThat(entries).hasSize(2);

        LedgerEntry debitEntry = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.DEBIT)
                .findFirst()
                .orElseThrow();

        LedgerEntry creditEntry = entries.stream()
                .filter(e -> e.getEntryType() == LedgerEntryType.CREDIT)
                .findFirst()
                .orElseThrow();

        assertThat(debitEntry.getAccountId()).isEqualTo(senderId);
        assertThat(debitEntry.getAmount()).isEqualByComparingTo("250.50");
        assertThat(debitEntry.getRunningBalance()).isEqualByComparingTo("749.50");

        assertThat(creditEntry.getAccountId()).isEqualTo(receiverId);
        assertThat(creditEntry.getAmount()).isEqualByComparingTo("250.50");
        assertThat(creditEntry.getRunningBalance()).isEqualByComparingTo("750.50");

        // Verify account balances updated
        assertThat(senderAccount.getBalance()).isEqualByComparingTo("749.50");
        assertThat(receiverAccount.getBalance()).isEqualByComparingTo("750.50");

        // Invariant: SUM(DEBIT) == SUM(CREDIT)
        assertThat(debitEntry.getAmount()).isEqualTo(creditEntry.getAmount());
    }

    @Test
    @DisplayName("Should throw LedgerImbalanceException and abort if total DEBIT does not match total CREDIT")
    void testValidateLedgerInvariant_Imbalance_ThrowsException() {
        // Arrange unbalanced entries
        LedgerEntry debit = new LedgerEntry(
                UUID.randomUUID(), UUID.randomUUID(), senderId,
                LedgerEntryType.DEBIT, new BigDecimal("100.00"), new BigDecimal("900.00"), Instant.now()
        );
        LedgerEntry credit = new LedgerEntry(
                UUID.randomUUID(), UUID.randomUUID(), receiverId,
                LedgerEntryType.CREDIT, new BigDecimal("95.00"), new BigDecimal("595.00"), Instant.now()
        );

        List<LedgerEntry> unbalancedEntries = List.of(debit, credit);

        // Act & Assert
        assertThatThrownBy(() -> ledgerService.validateLedgerInvariant(unbalancedEntries))
                .isInstanceOf(LedgerImbalanceException.class)
                .hasMessageContaining("LEDGER INVARIANT VIOLATION");
    }

    @Test
    @DisplayName("Should throw InsufficientFundsException when sender balance is below transfer amount")
    void testPostTransaction_InsufficientFunds() {
        // Arrange
        Transaction tx = new Transaction(
                UUID.randomUUID(),
                "REQ-002",
                senderId,
                receiverId,
                new BigDecimal("1500.00"), // Greater than Alice's 1000.00
                "USD",
                PaymentRail.RTP,
                TransactionStatus.SETTLED,
                TransactionType.TRANSFER,
                Instant.now(),
                Instant.now(),
                null
        );

        when(accountRepository.findById(senderId)).thenReturn(Optional.of(senderAccount));
        when(accountRepository.findById(receiverId)).thenReturn(Optional.of(receiverAccount));

        // Act & Assert
        assertThatThrownBy(() -> ledgerService.postTransaction(tx))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("insufficient balance");

        verify(ledgerEntryRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("Should maintain exact BigDecimal precision without floating point inaccuracies")
    void testBigDecimalMonetaryPrecision() {
        // 0.10 + 0.20 in float/double is 0.30000000000000004
        // In PayOS-Lite, BigDecimal must be strictly 0.30
        BigDecimal val1 = new BigDecimal("0.10");
        BigDecimal val2 = new BigDecimal("0.20");
        BigDecimal sum = val1.add(val2).setScale(2, RoundingMode.HALF_EVEN);

        assertThat(sum.toString()).isEqualTo("0.30");
    }
}
