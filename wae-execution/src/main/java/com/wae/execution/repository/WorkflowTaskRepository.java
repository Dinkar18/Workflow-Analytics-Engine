package com.wae.execution.repository;

import com.wae.common.enums.WorkflowStatus;
import com.wae.execution.entity.WorkflowTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface WorkflowTaskRepository extends JpaRepository<WorkflowTask, Long> {
    Optional<WorkflowTask> findByTaskId(String taskId);
    long countByStatus(WorkflowStatus status);

    @Query("SELECT AVG(t.executionTime) FROM WorkflowTask t WHERE t.executionTime IS NOT NULL")
    Double findAverageExecutionTime();
}
