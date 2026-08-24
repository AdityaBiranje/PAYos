package com.payos.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payos.domain.entity.IdempotencyRecord;
import com.payos.exception.IdempotencyConflictException;
import com.payos.repository.IdempotencyRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyRecordRepository idempotencyRecordRepository, ObjectMapper objectMapper) {
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.objectMapper = objectMapper;
    }

    public String computeRequestHash(Object request) {
        try {
            String json = objectMapper.writeValueAsString(request);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        } catch (Exception e) {
            log.warn("Failed to serialize request for hash calculation: {}", e.getMessage());
            return String.valueOf(request.hashCode());
        }
    }

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> checkIdempotency(String key, String currentHash) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }

        Optional<IdempotencyRecord> recordOpt = idempotencyRecordRepository.findByIdempotencyKey(key);
        if (recordOpt.isPresent()) {
            IdempotencyRecord record = recordOpt.get();
            if (!record.getRequestHash().equals(currentHash)) {
                log.warn("Idempotency key {} reused with conflicting payload hash", key);
                throw new IdempotencyConflictException(
                        String.format("Idempotency key '%s' was previously used with a different request payload", key));
            }
            log.info("Idempotency key {} matched existing record. Returning cached response snapshot.", key);
            return Optional.of(record);
        }
        return Optional.empty();
    }

    @Transactional
    public void recordSuccess(String key, String requestHash, int status, Object responseBody) {
        if (key == null || key.isBlank()) {
            return;
        }

        try {
            String jsonBody = objectMapper.writeValueAsString(responseBody);
            IdempotencyRecord record = new IdempotencyRecord(key, requestHash, status, jsonBody, Instant.now());
            idempotencyRecordRepository.save(record);
            log.info("Recorded idempotency response for key {}", key);
        } catch (Exception e) {
            log.error("Failed to store idempotency record for key {}: {}", key, e.getMessage());
        }
    }
}
