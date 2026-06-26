package com.wae.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class WorkflowFailedEvent extends ApplicationEvent {
    private final String workflowId;
    private final String errorMessage;

    public WorkflowFailedEvent(Object source, String workflowId, String errorMessage) {
        super(source);
        this.workflowId = workflowId;
        this.errorMessage = errorMessage;
    }
}
