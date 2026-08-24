package com.payos.dto;

import java.util.List;
import java.util.Map;

public record AgentQueryResponse(
        String answer,
        List<String> toolsUsed,
        Map<String, Object> data
) {
    public static AgentQueryResponse of(String answer, List<String> toolsUsed, Map<String, Object> data) {
        return new AgentQueryResponse(
                answer,
                toolsUsed != null ? toolsUsed : List.of(),
                data != null ? data : Map.of()
        );
    }
}
