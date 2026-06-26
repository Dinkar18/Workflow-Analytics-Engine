package com.wae.execution.listener;

import com.wae.common.event.WorkflowCreatedEvent;
import com.wae.execution.service.WorkflowTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WorkflowCreationListener {

    private final WorkflowTemplateService templateService;

    @EventListener
    public void onWorkflowCreated(WorkflowCreatedEvent event) {
        templateService.createStepsForWorkflow(event.getWorkflowId(), event.getTemplate());
    }
}
