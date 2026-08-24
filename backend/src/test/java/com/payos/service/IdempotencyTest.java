package com.payos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payos.domain.entity.IdempotencyRecord;
import com.payos.dto.CreateTransactionRequest;
import com.payos.dto.TransactionResponse;
import com.payos.exception.IdempotencyConflictException;
import com.payos.repository.IdempotencyRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyTest {

    @Mock
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private IdempotencyService idempotencyService;

    private String idempotencyKey;
    private CreateTransactionRequest originalRequest;
    private String requestHash;

    @BeforeEach
    void setUp() {
        idempotencyKey = "IDEM-TEST-12345";
        originalRequest = new CreateTransactionRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("100.00"),
                "USD",
                com.payos.domain.enums.PaymentRail.RTP,
                com.payos.domain.enums.TransactionType.TRANSFER
        );
        requestHash = idempotencyService.computeRequestHash(originalRequest);
    }

    @Test
    @DisplayName("Should return cached snapshot on repeated request with the same idempotency key")
    void testCheckIdempotency_DuplicateRequest_ReturnsCached() {
        // Arrange
        IdempotencyRecord existingRecord = new IdempotencyRecord(
                idempotencyKey,
                requestHash,
                201,
                "{\"status\":\"SETTLED\",\"amount\":100.00}",
                Instant.now()
        );

        when(idempotencyRecordRepository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(existingRecord));

        // Act
        Optional<IdempotencyRecord> result = idempotencyService.checkIdempotency(idempotencyKey, requestHash);

        // Assert
        assertThat(result).isPresent();
        assertThat(result.get().getIdempotencyKey()).isEqualTo(idempotencyKey);
        assertThat(result.get().getResponseStatus()).isEqualTo(201);
    }

    @Test
    @DisplayName("Should throw IdempotencyConflictException when key is reused with different request payload")
    void testCheckIdempotency_ConflictingPayload_ThrowsException() {
        // Arrange: record exists with hash 'AAA', but current request has hash 'BBB'
        IdempotencyRecord existingRecord = new IdempotencyRecord(
                idempotencyKey,
                "DIFFERENT_HASH_AAA",
                201,
                "{}",
                Instant.now()
        );

        when(idempotencyRecordRepository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(existingRecord));

        // Act & Assert
        assertThatThrownBy(() -> idempotencyService.checkIdempotency(idempotencyKey, requestHash))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessageContaining("previously used with a different request payload");
    }

    @Test
    @DisplayName("Should record new successful response snapshot")
    void testRecordSuccess_SavesSnapshot() {
        // Act
        idempotencyService.recordSuccess(idempotencyKey, requestHash, 201, originalRequest);

        // Assert
        verify(idempotencyRecordRepository, times(1)).save(any(IdempotencyRecord.class));
    }
}
