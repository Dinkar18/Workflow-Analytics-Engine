package com.wae.analytics.service;

import com.wae.analytics.dto.DashboardResponse;
import com.wae.common.enums.WorkflowStatus;
import com.wae.execution.repository.WorkflowTaskRepository;
import com.wae.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final WorkflowRepository workflowRepository;
    private final WorkflowTaskRepository taskRepository;

    @Cacheable(value = "dashboard", key = "'metrics'")
    public DashboardResponse getDashboard() {
        long total = workflowRepository.count();
        long completed = workflowRepository.countByStatus(WorkflowStatus.COMPLETED);
        long failed = workflowRepository.countByStatus(WorkflowStatus.FAILED);
        long running = workflowRepository.countByStatus(WorkflowStatus.RUNNING);
        Double avgTime = taskRepository.findAverageExecutionTime();
        double successRate = total > 0 ? (double) completed / total * 100 : 0;

        return new DashboardResponse(total, completed, failed, running,
                avgTime != null ? avgTime : 0, Math.round(successRate * 100.0) / 100.0);
    }
}
