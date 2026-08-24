package com.payos.dto;

import jakarta.validation.constraints.NotBlank;

public record AgentQueryRequest(
        @NotBlank(message = "Query cannot be blank")
        String query
) {
}
