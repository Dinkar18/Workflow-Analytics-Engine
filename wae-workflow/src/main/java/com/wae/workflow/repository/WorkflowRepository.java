package com.wae.workflow.repository;

import com.wae.common.enums.WorkflowStatus;
import com.wae.workflow.entity.Workflow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkflowRepository extends JpaRepository<Workflow, Long> {
    Optional<Workflow> findByWorkflowId(String workflowId);
    Page<Workflow> findByUserId(Long userId, Pageable pageable);
    long countByStatus(WorkflowStatus status);
}
