package com.wae.execution.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "processing_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessingResult {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_id", nullable = false, unique = true)
    private Long workflowId;

    @Column(name = "total_rows")
    private int totalRows;

    @Column(name = "valid_rows")
    private int validRows;

    @Column(name = "invalid_rows")
    private int invalidRows;

    @Column(name = "columns_detected")
    private int columnsDetected;

    @Column(name = "column_names", length = 2000)
    private String columnNames; // comma-separated

    // Transform output
    @Column(name = "summary_json", length = 10000)
    private String summaryJson; // JSON string with aggregated stats

    @Column(name = "output_path")
    private String outputPath; // path to processed CSV output

    @Column(name = "total_time_ms")
    private long totalTimeMs;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { this.createdAt = LocalDateTime.now(); }
}
