package com.payos;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payos.domain.entity.Account;
import com.payos.domain.enums.AccountStatus;
import com.payos.domain.enums.AccountType;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionType;
import com.payos.dto.AccountRequest;
import com.payos.dto.CreateTransactionRequest;
import com.payos.repository.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransactionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AccountRepository accountRepository;

    private Account acc1;
    private Account acc2;

    @BeforeEach
    void setUp() {
        accountRepository.deleteAll();

        acc1 = new Account(
                UUID.randomUUID(), "ACC-INT-001", "Enterprise Alpha", AccountType.CHECKING,
                "USD", new BigDecimal("5000.00"), AccountStatus.ACTIVE, Instant.now()
        );
        acc2 = new Account(
                UUID.randomUUID(), "ACC-INT-002", "Enterprise Beta", AccountType.CHECKING,
                "USD", new BigDecimal("1000.00"), AccountStatus.ACTIVE, Instant.now()
        );

        accountRepository.save(acc1);
        accountRepository.save(acc2);
    }

    @Test
    @DisplayName("POST /api/accounts should create a new account successfully")
    void testCreateAccount() throws Exception {
        AccountRequest req = new AccountRequest("Global Logistics Corp", AccountType.CHECKING, "USD", new BigDecimal("15000.00"));

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountNumber", startsWith("ACC-")))
                .andExpect(jsonPath("$.ownerName", is("Global Logistics Corp")))
                .andExpect(jsonPath("$.balance", is(15000.00)))
                .andExpect(jsonPath("$.status", is("ACTIVE")));
    }

    @Test
    @DisplayName("POST /api/transactions without Idempotency-Key should return 400 Bad Request")
    void testInitiateTransaction_MissingIdempotencyKey() throws Exception {
        CreateTransactionRequest req = new CreateTransactionRequest(
                acc1.getId(), acc2.getId(), new BigDecimal("100.00"), "USD",
                PaymentRail.RTP, TransactionType.TRANSFER
        );

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Missing Header")));
    }

    @Test
    @DisplayName("POST /api/transactions with RTP rail should settle immediately and update ledger")
    void testInitiateTransaction_RtpInstantSettlement() throws Exception {
        CreateTransactionRequest req = new CreateTransactionRequest(
                acc1.getId(), acc2.getId(), new BigDecimal("250.00"), "USD",
                PaymentRail.RTP, TransactionType.TRANSFER
        );

        String idempotencyKey = "IT-KEY-" + UUID.randomUUID();

        mockMvc.perform(post("/api/transactions")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("SETTLED")))
                .andExpect(jsonPath("$.rail", is("RTP")))
                .andExpect(jsonPath("$.amount", is(250.00)))
                .andExpect(jsonPath("$.fromAccountNumber", is("ACC-INT-001")))
                .andExpect(jsonPath("$.toAccountNumber", is("ACC-INT-002")));
    }

    @Test
    @DisplayName("GET /api/accounts/{id}/ledger should return double-entry ledger records")
    void testGetAccountLedger() throws Exception {
        // Execute a transfer first
        CreateTransactionRequest req = new CreateTransactionRequest(
                acc1.getId(), acc2.getId(), new BigDecimal("100.00"), "USD",
                PaymentRail.RTP, TransactionType.TRANSFER
        );
        mockMvc.perform(post("/api/transactions")
                .header("Idempotency-Key", "LEDGER-KEY-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));

        // Retrieve ledger for sender account
        mockMvc.perform(get("/api/accounts/" + acc1.getId() + "/ledger"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.content[0].entryType", is("DEBIT")))
                .andExpect(jsonPath("$.content[0].amount", is(100.00)));
    }
}
