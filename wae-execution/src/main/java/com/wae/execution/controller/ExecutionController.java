package com.wae.execution.controller;

import com.wae.common.dto.ApiResponse;
import com.wae.execution.dto.TaskResponse;
import com.wae.execution.dto.WorkflowDetailResponse;
import com.wae.execution.entity.ProcessingResult;
import com.wae.execution.entity.WorkflowStep;
import com.wae.execution.entity.WorkflowTask;
import com.wae.execution.repository.ProcessingResultRepository;
import com.wae.execution.repository.WorkflowStepRepository;
import com.wae.execution.service.ExecutionService;
import com.wae.execution.service.WorkflowTemplateService;
import com.wae.workflow.entity.Workflow;
import com.wae.workflow.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/workflow")
@RequiredArgsConstructor
public class ExecutionController {

    private final ExecutionService executionService;
    private final WorkflowService workflowService;
    private final WorkflowStepRepository stepRepository;
    private final ProcessingResultRepository resultRepository;
    private final WorkflowTemplateService templateService;

    @PostMapping("/{workflowId}/execute")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<TaskResponse> execute(@PathVariable String workflowId) {
        WorkflowTask task = executionService.triggerExecution(workflowId);
        return ApiResponse.accepted(new TaskResponse(task.getTaskId(), workflowId, task.getStatus().name()));
    }

    @PostMapping("/{workflowId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<TaskResponse> retry(@PathVariable String workflowId) {
        WorkflowTask task = executionService.triggerRetry(workflowId);
        return ApiResponse.accepted(new TaskResponse(task.getTaskId(), workflowId, task.getStatus().name()));
    }

    @GetMapping("/{workflowId}/detail")
    public ApiResponse<WorkflowDetailResponse> getDetail(@PathVariable String workflowId) {
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        List<WorkflowStep> steps = stepRepository.findByWorkflowIdOrderByStepOrder(workflow.getId());

        List<WorkflowDetailResponse.StepResponse> stepResponses = steps.stream()
                .map(s -> new WorkflowDetailResponse.StepResponse(s.getStepOrder(), s.getStepType().name(), s.getStepName(),
                        s.getStatus().name(), s.getExecutionTime(), s.getErrorMessage(), s.getRetryCount()))
                .toList();

        return ApiResponse.success(new WorkflowDetailResponse(
                workflow.getWorkflowId(), workflow.getTitle(), workflow.getDescription(),
                workflow.getStatus().name(), workflow.getCreatedAt(), stepResponses));
    }

    @GetMapping("/{workflowId}/result")
    public ApiResponse<Object> getResult(@PathVariable String workflowId) {
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        ProcessingResult result = resultRepository.findByWorkflowId(workflow.getId())
                .orElseThrow(() -> new com.wae.common.exception.ResourceNotFoundException("No result yet — execute the workflow first"));

        // Return the JSON directly so the UI can render it
        try {
            Object json = new com.fasterxml.jackson.databind.ObjectMapper().readValue(result.getSummaryJson(), Object.class);
            return ApiResponse.success(json);
        } catch (Exception e) {
            return ApiResponse.success(result.getSummaryJson());
        }
    }

    @GetMapping("/templates")
    public ApiResponse<List<String>> getTemplates() {
        return ApiResponse.success(templateService.getAvailableTemplates());
    }
}
