package com.wae.analytics.listener;

import com.wae.common.event.WorkflowCompletedEvent;
import com.wae.common.event.WorkflowFailedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExecutionEventListener {

    private final CacheManager cacheManager;

    @EventListener
    public void onWorkflowCompleted(WorkflowCompletedEvent event) {
        evictDashboardCache();
        log.info("Workflow {} completed, cache evicted", event.getWorkflowId());
    }

    @EventListener
    public void onWorkflowFailed(WorkflowFailedEvent event) {
        evictDashboardCache();
        log.warn("Workflow {} failed: {}, cache evicted", event.getWorkflowId(), event.getErrorMessage());
    }

    private void evictDashboardCache() {
        var cache = cacheManager.getCache("dashboard");
        if (cache != null) {
            cache.clear();
        }
    }
}
