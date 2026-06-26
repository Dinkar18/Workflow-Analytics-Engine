package com.wae.execution.repository;

import com.wae.execution.entity.ProcessingResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProcessingResultRepository extends JpaRepository<ProcessingResult, Long> {
    Optional<ProcessingResult> findByWorkflowId(Long workflowId);
}
