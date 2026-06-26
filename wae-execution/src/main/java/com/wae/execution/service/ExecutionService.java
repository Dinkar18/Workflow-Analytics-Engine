package com.wae.execution.service;

import com.wae.common.enums.WorkflowStatus;
import com.wae.common.event.WorkflowCompletedEvent;
import com.wae.common.event.WorkflowFailedEvent;
import com.wae.common.exception.BusinessException;
import com.wae.execution.entity.ProcessingResult;
import com.wae.execution.entity.WorkflowStep;
import com.wae.execution.entity.WorkflowTask;
import com.wae.execution.pipeline.PipelineExecutor;
import com.wae.execution.repository.ProcessingResultRepository;
import com.wae.execution.repository.WorkflowStepRepository;
import com.wae.execution.repository.WorkflowTaskRepository;
import com.wae.workflow.entity.Workflow;
import com.wae.workflow.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExecutionService {

    private final WorkflowService workflowService;
    private final WorkflowTaskRepository taskRepository;
    private final WorkflowStepRepository stepRepository;
    private final ProcessingResultRepository resultRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AsyncExecutionWorker asyncWorker;
    private final PipelineExecutor pipelineExecutor;

    @Transactional
    public WorkflowTask triggerExecution(String workflowId) {
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        workflowService.validateCanExecute(workflow);
        workflowService.updateStatus(workflowId, WorkflowStatus.RUNNING);

        // Reset steps
        List<WorkflowStep> steps = stepRepository.findByWorkflowIdOrderByStepOrder(workflow.getId());
        steps.forEach(s -> { s.setStatus(WorkflowStatus.PENDING); s.setErrorMessage(null); s.setExecutionTime(null); s.setStartedAt(null); s.setCompletedAt(null); });
        stepRepository.saveAll(steps);

        WorkflowTask task = WorkflowTask.builder().workflow(workflow).status(WorkflowStatus.RUNNING).startedAt(LocalDateTime.now()).build();
        task = taskRepository.save(task);

        asyncWorker.executeSteps(workflow.getId(), workflow.getWorkflowId(), task.getTaskId());
        return task;
    }

    @Transactional
    public WorkflowTask triggerRetry(String workflowId) {
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        workflowService.validateCanRetry(workflow);
        workflowService.updateStatus(workflowId, WorkflowStatus.RUNNING);

        // Reset ALL steps so pipeline re-runs from the beginning (state is not persisted between runs)
        List<WorkflowStep> steps = stepRepository.findByWorkflowIdOrderByStepOrder(workflow.getId());
        steps.forEach(s -> { s.setStatus(WorkflowStatus.PENDING); s.setErrorMessage(null); s.setExecutionTime(null); s.setStartedAt(null); s.setCompletedAt(null); });
        stepRepository.saveAll(steps);

        WorkflowTask task = WorkflowTask.builder().workflow(workflow).status(WorkflowStatus.RETRYING).startedAt(LocalDateTime.now()).build();
        task = taskRepository.save(task);

        asyncWorker.executeSteps(workflow.getId(), workflow.getWorkflowId(), task.getTaskId());
        return task;
    }

    public void executeStep(WorkflowStep step, String template, Map<String, String> params, Long workflowDbId) throws Exception {
        pipelineExecutor.executeStep(step, template, params, workflowDbId);
    }

    @Transactional
    public void markStepRunning(Long stepId) {
        WorkflowStep step = stepRepository.findById(stepId).orElseThrow();
        step.setStatus(WorkflowStatus.RUNNING);
        step.setStartedAt(LocalDateTime.now());
        stepRepository.save(step);
    }

    @Transactional
    public void markStepCompleted(Long stepId, long elapsed) {
        WorkflowStep step = stepRepository.findById(stepId).orElseThrow();
        step.setStatus(WorkflowStatus.COMPLETED);
        step.setExecutionTime(elapsed);
        step.setCompletedAt(LocalDateTime.now());
        stepRepository.save(step);
    }

    @Transactional
    public void markStepFailed(Long stepId, String error) {
        WorkflowStep step = stepRepository.findById(stepId).orElseThrow();
        step.setStatus(WorkflowStatus.FAILED);
        step.setErrorMessage(error);
        step.setCompletedAt(LocalDateTime.now());
        stepRepository.save(step);
    }

    @Transactional
    public void completeWorkflow(String workflowId, String taskId, long totalElapsed) {
        Workflow workflow = workflowService.findByWorkflowId(workflowId);
        workflowService.updateStatus(workflowId, WorkflowStatus.COMPLETED);
        WorkflowTask task = taskRepository.findByTaskId(taskId).orElseThrow();
        task.setStatus(WorkflowStatus.COMPLETED);
        task.setExecutionTime(totalElapsed);
        task.setCompletedAt(LocalDateTime.now());
        taskRepository.save(task);

        // Update total time on result
        resultRepository.findByWorkflowId(workflow.getId()).ifPresent(r -> {
            r.setTotalTimeMs(totalElapsed);
            resultRepository.save(r);
        });

        eventPublisher.publishEvent(new WorkflowCompletedEvent(this, workflowId, totalElapsed));
        log.info("Workflow {} completed in {}ms", workflowId, totalElapsed);
    }

    @Transactional
    public void failWorkflow(String workflowId, String taskId, String error, long totalElapsed) {
        workflowService.updateStatus(workflowId, WorkflowStatus.FAILED);
        WorkflowTask task = taskRepository.findByTaskId(taskId).orElseThrow();
        task.setStatus(WorkflowStatus.FAILED);
        task.setExecutionTime(totalElapsed);
        task.setErrorMessage(error);
        task.setCompletedAt(LocalDateTime.now());
        taskRepository.save(task);
        eventPublisher.publishEvent(new WorkflowFailedEvent(this, workflowId, error));
        log.error("Workflow {} failed: {}", workflowId, error);
    }
}
