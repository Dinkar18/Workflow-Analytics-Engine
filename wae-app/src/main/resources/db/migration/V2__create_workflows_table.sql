CREATE TABLE workflows (
    id           BIGSERIAL PRIMARY KEY,
    workflow_id  VARCHAR(36) NOT NULL UNIQUE,
    user_id      BIGINT NOT NULL REFERENCES users(id),
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    version      INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT chk_workflow_status CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED','RETRYING'))
);

CREATE INDEX idx_workflows_user_id ON workflows(user_id);
CREATE INDEX idx_workflows_status ON workflows(status);
