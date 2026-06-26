# Business Requirement Document (BRD)
## Workflow Analytics Engine (WAE)

**Version:** 1.0  
**Date:** 2026-06-23  
**Author:** Arya DK

---

## 1. Problem Statement

Organizations execute long-running business workflows (data imports, report generation, analytics processing, file processing). Existing systems run these synchronously, causing:

- High latency and request timeouts
- Poor scalability under concurrent load
- Zero visibility into execution progress
- No automated failure recovery
- No centralized metrics/analytics

**Goal:** Build a scalable backend platform that orchestrates workflow execution asynchronously while providing analytics, monitoring, and failure management.

---

## 2. Business Objectives

| # | Objective |
|---|-----------|
| 1 | Enable users to create and manage workflows |
| 2 | Execute workflows asynchronously with status tracking |
| 3 | Automatically retry failed workflows with backoff |
| 4 | Provide real-time analytics dashboard |
| 5 | Monitor system health and performance |

---

## 3. Stakeholders

### Primary Users
| Role | Responsibilities |
|------|-----------------|
| Admin | System configuration, user management, full access |
| User | Workflow creation, execution, monitoring |

### Secondary Users
| Role | Responsibilities |
|------|-----------------|
| Operations Team | System monitoring, incident response |
| Engineering Team | Integration, extension, maintenance |

---

## 4. Functional Requirements

### FR-1: User Management

| Feature | Description |
|---------|-------------|
| Signup | Register with email + password |
| Login | Authenticate and receive JWT token |
| Authentication | Stateless JWT-based auth |
| Authorization | Role-based access (ADMIN, USER) |

### FR-2: Workflow Management

**Create Workflow:**
```json
// Request
POST /workflow
{
  "title": "Sales Report Generation",
  "description": "Generate monthly sales report"
}

// Response
{
  "workflowId": "WF123",
  "status": "PENDING",
  "createdAt": "2026-06-23T12:00:00Z"
}
```

**Workflow States:**
```
PENDING → RUNNING → COMPLETED
                  → FAILED → RETRYING → RUNNING (max 3 retries)
```

### FR-3: Workflow Execution

- Execution is **asynchronous** — API returns immediately
- Background worker picks up and processes workflow
- State transitions are persisted and tracked
- Events emitted on each state change

### FR-4: Retry Mechanism

| Parameter | Value |
|-----------|-------|
| Max retries | 3 |
| Backoff strategy | Exponential |
| Delays | 1s → 2s → 4s |
| Retry conditions | Network timeout, API failure, DB failure |

### FR-5: Analytics Dashboard

| Metric | Description |
|--------|-------------|
| Total workflows | Count of all workflows |
| Completed | Successfully finished |
| Failed | Terminally failed (exhausted retries) |
| Avg processing time | Mean execution duration |
| Success rate | completed / total × 100 |

---

## 5. Non-Functional Requirements

| Requirement | Target |
|-------------|--------|
| API latency (GET) | < 200ms |
| Availability | 99.9% |
| Throughput | 1000 workflows/hour |
| Authentication | JWT (stateless) |
| Password storage | BCrypt hashed |
| Data at rest | Encrypted (AES-256) |

---

## 6. REST API Contract

### Authentication
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/auth/signup` | Register new user |
| POST | `/auth/login` | Login, returns JWT |

### Workflow
| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| POST | `/workflow` | Create workflow | USER, ADMIN |
| GET | `/workflow/{id}` | Get workflow by ID | USER, ADMIN |
| GET | `/workflow` | List user's workflows | USER, ADMIN |
| POST | `/workflow/{id}/execute` | Trigger execution | USER, ADMIN |
| POST | `/workflow/{id}/retry` | Retry failed workflow | USER, ADMIN |

### Analytics
| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| GET | `/dashboard` | Dashboard summary | ADMIN |
| GET | `/metrics` | Detailed metrics | ADMIN |

---

## 7. Production Engineering Requirements

| Concept | Implementation |
|---------|---------------|
| Caching | Redis, TTL 24h for dashboard metrics |
| Rate Limiting | 10 requests/sec per user |
| Circuit Breaker | Resilience4j (CLOSED → OPEN → HALF_OPEN) |
| Exponential Backoff | Spring Retry (1s → 2s → 4s) |
| Health Checks | Spring Actuator endpoints |

---

## 8. Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Java 17 |
| Framework | Spring Boot 3.x |
| Database | PostgreSQL 15 |
| Cache | Redis 7 |
| Containerization | Docker + Docker Compose |
| Storage | AWS S3 (future) |
| Frontend | React (future phase) |

---

## 9. Success Criteria

- [ ] User can signup, login, and receive JWT
- [ ] User can create, list, and view workflows
- [ ] Workflow execution runs asynchronously
- [ ] Failed workflows auto-retry with exponential backoff
- [ ] Dashboard returns accurate real-time metrics
- [ ] System handles 1000 workflows/hour without degradation
- [ ] All GET APIs respond within 200ms

---

## 10. Out of Scope (Phase 1)

- React UI (API-first approach)
- Multi-tenant support
- Workflow DAG/step composition
- Email/webhook notifications
- AWS S3 integration
