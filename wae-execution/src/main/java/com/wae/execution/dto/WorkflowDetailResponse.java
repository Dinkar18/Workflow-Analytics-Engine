package com.wae.execution.dto;

import java.time.LocalDateTime;
import java.util.List;

public record WorkflowDetailResponse(
        String workflowId,
        String title,
        String description,
        String status,
        LocalDateTime createdAt,
        List<StepResponse> steps
) {
    public record StepResponse(
            int stepOrder,
            String stepType,
            String stepName,
            String status,
            Long executionTimeMs,
            String errorMessage,
            int retryCount
    ) {}
}
