package com.wae.execution.service;

import com.wae.common.enums.WorkflowStatus;
import com.wae.execution.entity.WorkflowStep;
import com.wae.execution.repository.WorkflowStepRepository;
import com.wae.workflow.entity.Workflow;
import com.wae.workflow.service.WorkflowService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class AsyncExecutionWorker {

    private final ExecutionService executionService;
    private final WorkflowStepRepository stepRepository;
    private final WorkflowService workflowService;

    public AsyncExecutionWorker(@Lazy ExecutionService executionService,
                                 WorkflowStepRepository stepRepository,
                                 WorkflowService workflowService) {
        this.executionService = executionService;
        this.stepRepository = stepRepository;
        this.workflowService = workflowService;
    }

    @Async("workflowExecutor")
    public void executeSteps(Long workflowDbId, String workflowId, String taskId) {
        long totalStart = System.currentTimeMillis();
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        List<WorkflowStep> steps = stepRepository.findByWorkflowIdOrderByStepOrder(workflowDbId);

        // Extract template from workflow title/description or default
        String template = extractTemplate(workflow);
        Map<String, String> params = extractParams(workflow);

        log.info("Executing pipeline '{}' (template={}, {} steps)", workflow.getTitle(), template, steps.size());

        for (WorkflowStep step : steps) {
            if (step.getStatus() == WorkflowStatus.COMPLETED) continue;

            executionService.markStepRunning(step.getId());
            long stepStart = System.currentTimeMillis();

            try {
                executionService.executeStep(step, template, params, workflowDbId);
                long elapsed = System.currentTimeMillis() - stepStart;
                executionService.markStepCompleted(step.getId(), elapsed);
                log.info("  ✓ Step {}: {} ({}ms)", step.getStepOrder(), step.getStepName(), elapsed);
            } catch (Exception e) {
                executionService.markStepFailed(step.getId(), e.getMessage());
                long totalElapsed = System.currentTimeMillis() - totalStart;
                log.error("  ✗ Step {}: {} — {}", step.getStepOrder(), step.getStepName(), e.getMessage());
                executionService.failWorkflow(workflowId, taskId, "Step " + step.getStepOrder() + ": " + e.getMessage(), totalElapsed);
                return;
            }
        }

        long totalElapsed = System.currentTimeMillis() - totalStart;
        executionService.completeWorkflow(workflowId, taskId, totalElapsed);
    }

    private String extractTemplate(Workflow workflow) {
        String desc = workflow.getDescription() != null ? workflow.getDescription().toLowerCase() : "";
        if (desc.contains("template:weather")) return "WEATHER";
        if (desc.contains("template:github")) return "GITHUB";
        if (desc.contains("template:country")) return "COUNTRY";
        // Default based on title
        String title = workflow.getTitle().toLowerCase();
        if (title.contains("weather")) return "WEATHER";
        if (title.contains("github") || title.contains("repo")) return "GITHUB";
        if (title.contains("country") || title.contains("economic")) return "COUNTRY";
        return "WEATHER";
    }

    private Map<String, String> extractParams(Workflow workflow) {
        Map<String, String> params = new HashMap<>();
        String desc = workflow.getDescription() != null ? workflow.getDescription() : "";
        // Parse "key:value" pairs from description
        for (String part : desc.split("[,;\\n]")) {
            String[] kv = part.trim().split(":", 2);
            if (kv.length == 2) params.put(kv[0].trim().toLowerCase(), kv[1].trim());
        }
        return params;
    }
}
