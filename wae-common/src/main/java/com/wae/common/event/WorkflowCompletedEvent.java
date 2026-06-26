package com.wae.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class WorkflowCompletedEvent extends ApplicationEvent {
    private final String workflowId;
    private final long executionTimeMs;

    public WorkflowCompletedEvent(Object source, String workflowId, long executionTimeMs) {
        super(source);
        this.workflowId = workflowId;
        this.executionTimeMs = executionTimeMs;
    }
}
