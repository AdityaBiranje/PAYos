package com.payos.controller;

import com.payos.dto.AgentQueryRequest;
import com.payos.dto.AgentQueryResponse;
import com.payos.service.agent.AgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/agent")
@Tag(name = "AI Agent Assistant", description = "Embedded autonomous banking assistant executing ledger, compliance, and anomaly tool calls")
public class AgentController {

    private final AgentService agentService;

    public AgentController(AgentService agentService) {
        this.agentService = agentService;
    }

    @PostMapping("/query")
    @Operation(summary = "Submit natural language query to AI agent",
               description = "Dispatches request to Spring AI agent, executes relevant tool calls against the live ledger, and logs interaction")
    public ResponseEntity<AgentQueryResponse> queryAgent(@Valid @RequestBody AgentQueryRequest request) {
        AgentQueryResponse response = agentService.processQuery(request);
        return ResponseEntity.ok(response);
    }
}
