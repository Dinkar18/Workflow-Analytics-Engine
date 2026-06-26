package com.wae.workflow.service;

import com.wae.common.event.WorkflowCreatedEvent;
import com.wae.common.exception.BusinessException;
import com.wae.common.exception.ResourceNotFoundException;
import com.wae.common.enums.WorkflowStatus;
import com.wae.common.security.CurrentUserProvider;
import com.wae.workflow.dto.*;
import com.wae.workflow.entity.Workflow;
import com.wae.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final WorkflowRepository workflowRepository;
    private final CurrentUserProvider currentUserProvider;
    private final UserLookup userLookup;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public WorkflowResponse create(WorkflowRequest request) {
        String email = currentUserProvider.getCurrentUserEmail();
        Long userId = userLookup.getUserIdByEmail(email);

        Workflow workflow = Workflow.builder()
                .title(request.title())
                .description(request.description())
                .userId(userId)
                .build();
        workflowRepository.save(workflow);

        eventPublisher.publishEvent(new WorkflowCreatedEvent(this, workflow.getId(), request.template()));
        return toResponse(workflow);
    }

    @Transactional(readOnly = true)
    public WorkflowResponse getById(String workflowId) {
        return toResponse(findByWorkflowId(workflowId));
    }

    @Transactional(readOnly = true)
    public Page<WorkflowResponse> listForCurrentUser(Pageable pageable) {
        String email = currentUserProvider.getCurrentUserEmail();
        Long userId = userLookup.getUserIdByEmail(email);
        return workflowRepository.findByUserId(userId, pageable).map(this::toResponse);
    }

    @Transactional
    public Workflow updateStatus(String workflowId, WorkflowStatus status) {
        Workflow workflow = findByWorkflowId(workflowId);
        workflow.setStatus(status);
        return workflowRepository.save(workflow);
    }

    public Workflow findByWorkflowId(String workflowId) {
        return workflowRepository.findByWorkflowId(workflowId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow not found: " + workflowId));
    }

    public void validateCanExecute(Workflow workflow) {
        if (workflow.getStatus() == WorkflowStatus.RUNNING || workflow.getStatus() == WorkflowStatus.RETRYING) {
            throw new BusinessException("Workflow is already running");
        }
    }

    public void validateCanRetry(Workflow workflow) {
        if (workflow.getStatus() != WorkflowStatus.FAILED) {
            throw new BusinessException("Only FAILED workflows can be retried");
        }
    }

    private WorkflowResponse toResponse(Workflow w) {
        return new WorkflowResponse(w.getWorkflowId(), w.getTitle(), w.getDescription(),
                w.getStatus().name(), w.getCreatedAt());
    }
}
