package com.payos.service.agent;

import com.payos.domain.entity.Account;
import com.payos.domain.entity.AnomalyFlag;
import com.payos.domain.entity.LedgerEntry;
import com.payos.domain.entity.Transaction;
import com.payos.domain.enums.*;
import com.payos.repository.AccountRepository;
import com.payos.repository.AnomalyFlagRepository;
import com.payos.repository.LedgerEntryRepository;
import com.payos.repository.TransactionRepository;
import com.payos.service.AnomalyDetectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentToolsTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private AnomalyFlagRepository anomalyFlagRepository;

    @Mock
    private AnomalyDetectionService anomalyDetectionService;

    @InjectMocks
    private AgentTools agentTools;

    private UUID accountId;
    private Account account;

    @BeforeEach
    void setUp() {
        accountId = UUID.randomUUID();
        account = new Account(
                accountId, "ACC-10001", "Acme Corp", AccountType.CHECKING,
                "USD", new BigDecimal("75000.00"), AccountStatus.ACTIVE, Instant.now()
        );
    }

    @Test
    @DisplayName("Tool getAccountBalance should return live balance and account metadata")
    void testGetAccountBalance() {
        when(accountRepository.findByAccountNumber("ACC-10001")).thenReturn(Optional.of(account));

        Map<String, Object> result = agentTools.getAccountBalance("ACC-10001");

        assertThat(result).isNotNull();
        assertThat(result.get("accountNumber")).isEqualTo("ACC-10001");
        assertThat(result.get("balance")).isEqualTo("75000.00");
        assertThat(result.get("currency")).isEqualTo("USD");
        assertThat(result.get("ownerName")).isEqualTo("Acme Corp");
    }

    @Test
    @DisplayName("Tool draftComplianceNote should compile structured memo referencing transaction and ledger records")
    void testDraftComplianceNote() {
        UUID txId = UUID.randomUUID();
        Transaction tx = new Transaction(
                txId, "REQ-COMP-1", accountId, UUID.randomUUID(),
                new BigDecimal("50000.00"), "USD", PaymentRail.WIRE, TransactionStatus.SETTLED,
                TransactionType.TRANSFER, Instant.now(), Instant.now(), null
        );

        LedgerEntry debitEntry = new LedgerEntry(
                UUID.randomUUID(), txId, accountId, LedgerEntryType.DEBIT,
                new BigDecimal("50000.00"), new BigDecimal("25000.00"), Instant.now()
        );

        AnomalyFlag flag = new AnomalyFlag(
                UUID.randomUUID(), txId, AnomalyFlagType.LARGE_AMOUNT, AnomalySeverity.HIGH,
                "High value wire", AnomalyStatus.OPEN, Instant.now()
        );

        when(transactionRepository.findById(txId)).thenReturn(Optional.of(tx));
        when(ledgerEntryRepository.findByTransactionId(txId)).thenReturn(List.of(debitEntry));
        when(anomalyFlagRepository.findByTransactionId(txId)).thenReturn(List.of(flag));
        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        Map<String, Object> response = agentTools.draftComplianceNote(txId);

        assertThat(response).isNotNull();
        assertThat(response.get("transactionId")).isEqualTo(txId.toString());
        String memo = (String) response.get("complianceNote");
        assertThat(memo).contains("BSA/AML COMPLIANCE MEMORANDUM");
        assertThat(memo).contains("50000.00 USD");
        assertThat(memo).contains("Acme Corp");
        assertThat(memo).contains("LARGE_AMOUNT");
    }
}
