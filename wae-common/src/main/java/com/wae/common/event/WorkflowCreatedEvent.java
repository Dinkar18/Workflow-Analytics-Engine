package com.wae.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class WorkflowCreatedEvent extends ApplicationEvent {
    private final Long workflowId;
    private final String template;

    public WorkflowCreatedEvent(Object source, Long workflowId, String template) {
        super(source);
        this.workflowId = workflowId;
        this.template = template;
    }
}
