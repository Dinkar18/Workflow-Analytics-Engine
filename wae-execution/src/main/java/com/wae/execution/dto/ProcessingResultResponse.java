package com.wae.execution.dto;

public record ProcessingResultResponse(
        int totalRows,
        int validRows,
        int invalidRows,
        int columnsDetected,
        String columnNames,
        String summaryJson,
        long totalTimeMs
) {}
