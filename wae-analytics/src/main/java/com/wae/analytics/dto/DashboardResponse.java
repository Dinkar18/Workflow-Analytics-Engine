package com.wae.analytics.dto;

public record DashboardResponse(
        long totalWorkflows,
        long completedWorkflows,
        long failedWorkflows,
        long runningWorkflows,
        double avgProcessingTimeMs,
        double successRate
) {}
