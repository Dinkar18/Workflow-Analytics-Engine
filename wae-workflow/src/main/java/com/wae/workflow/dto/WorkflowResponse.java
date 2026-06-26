package com.wae.workflow.dto;

import java.time.LocalDateTime;

public record WorkflowResponse(
        String workflowId,
        String title,
        String description,
        String status,
        LocalDateTime createdAt
) {}
