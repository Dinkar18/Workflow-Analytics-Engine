CREATE TABLE workflow_tasks (
    id              BIGSERIAL PRIMARY KEY,
    task_id         VARCHAR(36) NOT NULL UNIQUE,
    workflow_id     BIGINT NOT NULL REFERENCES workflows(id),
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    retry_count     INTEGER NOT NULL DEFAULT 0,
    max_retries     INTEGER NOT NULL DEFAULT 3,
    execution_time  BIGINT,
    error_message   TEXT,
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_task_status CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED','RETRYING'))
);

CREATE INDEX idx_tasks_workflow_id ON workflow_tasks(workflow_id);
CREATE INDEX idx_tasks_status ON workflow_tasks(status);
