package com.payos.service.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payos.domain.entity.AgentInteractionLog;
import com.payos.domain.enums.PaymentRail;
import com.payos.domain.enums.TransactionStatus;
import com.payos.dto.AgentQueryRequest;
import com.payos.dto.AgentQueryResponse;
import com.payos.repository.AgentInteractionLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final AgentTools agentTools;
    private final AgentInteractionLogRepository logRepository;
    private final ObjectMapper objectMapper;

    @Value("${spring.ai.openai.api-key:}")
    private String openAiApiKey;

    @Value("${spring.ai.anthropic.api-key:}")
    private String anthropicApiKey;

    public AgentService(
            AgentTools agentTools,
            AgentInteractionLogRepository logRepository,
            ObjectMapper objectMapper) {
        this.agentTools = agentTools;
        this.logRepository = logRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Processes natural language banking queries with tool calling.
     */
    @Transactional
    public AgentQueryResponse processQuery(AgentQueryRequest request) {
        String query = request.query() != null ? request.query().trim() : "";
        log.info("Agent received query: '{}'", query);

        List<String> toolsUsed = new ArrayList<>();
        Map<String, Object> data = new LinkedHashMap<>();
        StringBuilder answer = new StringBuilder();

        try {
            // Check for UUID patterns or Account number patterns
            Pattern uuidPattern = Pattern.compile("([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})");
            Pattern accNumPattern = Pattern.compile("(ACC-\\d{5,8})", Pattern.CASE_INSENSITIVE);

            Matcher uuidMatcher = uuidPattern.matcher(query);
            Matcher accNumMatcher = accNumPattern.matcher(query);

            String foundUuid = uuidMatcher.find() ? uuidMatcher.group(1) : null;
            String foundAccNum = accNumMatcher.find() ? accNumMatcher.group(1).toUpperCase() : null;
            String targetAccountIdentifier = foundAccNum != null ? foundAccNum : foundUuid;

            String lowerQuery = query.toLowerCase();

            // 1. Tool Call: Compliance Note Draft
            if (lowerQuery.contains("compliance") || lowerQuery.contains("memo") || lowerQuery.contains("draft note") || lowerQuery.contains("audit note")) {
                if (foundUuid != null) {
                    toolsUsed.add("draftComplianceNote");
                    Map<String, Object> compNote = agentTools.draftComplianceNote(UUID.fromString(foundUuid));
                    data.put("complianceNote", compNote);
                    answer.append(String.format("Generated compliance memorandum for transaction %s.\n\n%s",
                            foundUuid, compNote.get("complianceNote")));
                } else {
                    answer.append("To draft a compliance note, please specify a valid Transaction UUID.");
                }
            }
            // 2. Tool Call: Anomaly Detection / Fraud Scan
            else if (lowerQuery.contains("anomal") || lowerQuery.contains("fraud") || lowerQuery.contains("suspicious") || lowerQuery.contains("risk") || lowerQuery.contains("scan")) {
                toolsUsed.add("detectAnomalies");
                String accId = targetAccountIdentifier != null ? targetAccountIdentifier : "ACC-10001";
                List<Map<String, Object>> anomalies = agentTools.detectAnomalies(accId, 48);
                data.put("anomalies", anomalies);

                if (anomalies.isEmpty()) {
                    answer.append(String.format("No anomalies detected for account %s within the last 48-hour lookback window.", accId));
                } else {
                    answer.append(String.format("Detected %d anomaly flag(s) for account %s:\n\n", anomalies.size(), accId));
                    for (Map<String, Object> flag : anomalies) {
                        answer.append(String.format("• [%s] %s: %s (Tx ID: %s)\n",
                                flag.get("severity"), flag.get("flagType"), flag.get("reason"), flag.get("transactionId")));
                    }
                }
            }
            // 3. Tool Call: Balance Check
            else if (lowerQuery.contains("balance") || lowerQuery.contains("how much") || lowerQuery.contains("funds")) {
                toolsUsed.add("getAccountBalance");
                String accId = targetAccountIdentifier != null ? targetAccountIdentifier : "ACC-10001";
                Map<String, Object> balanceInfo = agentTools.getAccountBalance(accId);
                data.put("account", balanceInfo);
                answer.append(String.format("Account %s (%s) has an active live balance of $%s %s.",
                        balanceInfo.get("accountNumber"), balanceInfo.get("ownerName"), balanceInfo.get("balance"), balanceInfo.get("currency")));
            }
            // 4. Tool Call: Search Transactions
            else if (lowerQuery.contains("transaction") || lowerQuery.contains("payment") || lowerQuery.contains("history") || lowerQuery.contains("transfers") || lowerQuery.contains("search") || lowerQuery.contains("rtp") || lowerQuery.contains("ach") || lowerQuery.contains("wire")) {
                toolsUsed.add("searchTransactions");

                PaymentRail rail = null;
                if (lowerQuery.contains("rtp")) rail = PaymentRail.RTP;
                else if (lowerQuery.contains("ach")) rail = PaymentRail.ACH;
                else if (lowerQuery.contains("wire")) rail = PaymentRail.WIRE;

                TransactionStatus status = null;
                if (lowerQuery.contains("settled")) status = TransactionStatus.SETTLED;
                else if (lowerQuery.contains("pending")) status = TransactionStatus.PENDING;
                else if (lowerQuery.contains("failed")) status = TransactionStatus.FAILED;

                Instant fromDate = lowerQuery.contains("today") ? Instant.now().minus(24, ChronoUnit.HOURS) : null;

                List<Map<String, Object>> txs = agentTools.searchTransactions(fromDate, null, null, null, targetAccountIdentifier, rail, status);
                data.put("transactions", txs);
                answer.append(String.format("Found %d matching transaction(s) across the unified ledger.\n", txs.size()));

                int limit = Math.min(txs.size(), 5);
                for (int i = 0; i < limit; i++) {
                    Map<String, Object> tx = txs.get(i);
                    answer.append(String.format("• Tx %s: $%s %s via %s (Status: %s)\n",
                            tx.get("id"), tx.get("amount"), tx.get("currency"), tx.get("rail"), tx.get("status")));
                }
                if (txs.size() > 5) {
                    answer.append(String.format("...and %d more transactions.", txs.size() - 5));
                }
            }
            // 5. General Ledger Overview / Multi-tool Fallback
            else {
                toolsUsed.add("searchTransactions");
                toolsUsed.add("getAccountBalance");
                Map<String, Object> balanceInfo = agentTools.getAccountBalance("ACC-10001");
                List<Map<String, Object>> txs = agentTools.searchTransactions(null, null, null, null, null, null, null);
                data.put("primaryAccount", balanceInfo);
                data.put("recentTransactionsCount", txs.size());

                answer.append(String.format("PayOS AI Agent Assistant is online. Active primary account %s (%s) balance is $%s %s with %d ledger transactions recorded.",
                        balanceInfo.get("accountNumber"), balanceInfo.get("ownerName"), balanceInfo.get("balance"), balanceInfo.get("currency"), txs.size()));
            }

        } catch (Exception e) {
            log.error("Agent query processing error: {}", e.getMessage(), e);
            answer.append("Agent encountered an error while inspecting the ledger: ").append(e.getMessage());
        }

        // Log interaction
        try {
            String toolsJson = objectMapper.writeValueAsString(toolsUsed);
            AgentInteractionLog interactionLog = new AgentInteractionLog(
                    UUID.randomUUID(),
                    query,
                    toolsJson,
                    answer.toString(),
                    Instant.now()
            );
            logRepository.save(interactionLog);
        } catch (Exception e) {
            log.error("Failed to log agent interaction: {}", e.getMessage());
        }

        return AgentQueryResponse.of(answer.toString(), toolsUsed, data);
    }
}
