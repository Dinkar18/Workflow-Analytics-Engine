# High Level Design (HLD)
## Workflow Analytics Engine (WAE)

**Version:** 1.0  
**Date:** 2026-06-23  
**Architecture Style:** Modular Monolith

---

## 1. Architecture Overview

WAE is a **modular monolith** — a single deployable unit with strict internal module boundaries. This provides:

- Clear separation of concerns (like microservices)
- Simple deployment and debugging (like a monolith)
- Easy extraction to microservices later if needed
- Demonstrates all backend concepts without infrastructure overhead

---

## 2. System Context

```
┌─────────────┐         ┌─────────────────────────────────┐
│   Client    │ ──────► │         API Gateway              │
│  (Postman/  │ ◄────── │   (Rate Limit + Auth Filter)     │
│   React)    │         └──────────────┬──────────────────┘
└─────────────┘                        │
                                       ▼
                        ┌──────────────────────────────────┐
                        │        WAE Application           │
                        │  ┌─────────┐  ┌──────────────┐  │
                        │  │  Auth   │  │   Workflow    │  │
                        │  │ Module  │  │    Module     │  │
                        │  └─────────┘  └──────────────┘  │
                        │  ┌─────────────┐ ┌───────────┐  │
                        │  │  Execution  │ │ Analytics  │  │
                        │  │   Module    │ │  Module    │  │
                        │  └─────────────┘ └───────────┘  │
                        └──────────┬───────────┬───────────┘
                                   │           │
                        ┌──────────▼──┐  ┌─────▼─────┐
                        │ PostgreSQL  │  │   Redis    │
                        │  (Primary)  │  │  (Cache)   │
                        └─────────────┘  └───────────┘
```

---

## 3. Module Design

### Module Dependency Rules

```
wae-app (bootstrap)
  ├── depends on: all modules
  
wae-auth
  ├── depends on: wae-common
  ├── exposes: AuthService interface
  
wae-workflow
  ├── depends on: wae-common, wae-auth (for security context)
  ├── exposes: WorkflowService interface
  
wae-execution
  ├── depends on: wae-common, wae-workflow (for state updates)
  ├── exposes: ExecutionService interface
  
wae-analytics
  ├── depends on: wae-common
  ├── listens to: domain events from wae-execution
  
wae-common
  ├── depends on: nothing
  ├── exposes: DTOs, exceptions, shared utilities
```

### Inter-Module Communication

| Pattern | Usage |
|---------|-------|
| Direct method call | Sync operations (workflow CRUD) |
| Spring Application Events | Async decoupling (execution → analytics) |
| Shared interfaces | Module contracts (never direct class access) |

---

## 4. Component Design

### 4.1 Auth Module

**Responsibility:** User registration, authentication, JWT issuance/validation

```
wae-auth/
├── controller/    AuthController
├── service/       AuthService, JwtService
├── entity/        User
├── repository/    UserRepository
├── config/        SecurityConfig
└── filter/        JwtAuthenticationFilter
```

**Flow:**
1. User registers → password hashed (BCrypt) → stored in DB
2. User logs in → credentials validated → JWT issued (24h expiry)
3. Each request → JWT filter extracts token → validates → sets SecurityContext

### 4.2 Workflow Module

**Responsibility:** Workflow CRUD, state management

```
wae-workflow/
├── controller/    WorkflowController
├── service/       WorkflowService
├── entity/        Workflow
├── repository/    WorkflowRepository
├── dto/           WorkflowRequest, WorkflowResponse
└── mapper/        WorkflowMapper
```

### 4.3 Execution Module

**Responsibility:** Async execution, retry, circuit breaker, state machine

```
wae-execution/
├── service/       ExecutionService
├── worker/        WorkflowWorker (async thread pool)
├── retry/         RetryHandler (exponential backoff)
├── circuit/       CircuitBreakerConfig
├── entity/        WorkflowTask
├── repository/    WorkflowTaskRepository
└── event/         ExecutionEventPublisher
```

**Key Design Decisions:**
- `ThreadPoolTaskExecutor` with configurable pool size (default: 10)
- Spring Retry with `@Retryable` (max 3, backoff 1s/2s/4s)
- Resilience4j CircuitBreaker wraps external call simulation
- State transitions are atomic (optimistic locking)

### 4.4 Analytics Module

**Responsibility:** Metrics aggregation, caching, dashboard

```
wae-analytics/
├── controller/    DashboardController
├── service/       AnalyticsService
├── listener/      ExecutionEventListener
├── dto/           DashboardResponse, MetricsResponse
└── cache/         CacheConfig
```

**Caching Strategy:**
- Dashboard metrics cached in Redis (TTL: 24h)
- Cache invalidated on workflow state change events
- Fallback to DB query on cache miss

---

## 5. Data Flow

### Workflow Execution Flow

```
1. User calls POST /workflow/{id}/execute
2. Controller validates request + auth
3. WorkflowService sets status = RUNNING
4. ExecutionService submits to async thread pool
5. Worker executes workflow logic
6. On success: status = COMPLETED, emit CompletedEvent
7. On failure: RetryHandler kicks in (up to 3 times)
8. After max retries: status = FAILED, emit FailedEvent
9. AnalyticsListener receives event, updates metrics, invalidates cache
```

### State Machine

```
                    ┌──────────────────┐
                    │                  │
         ┌─────────▼──────────┐       │ retry (max 3)
         │      PENDING       │       │
         └─────────┬──────────┘       │
                   │ execute           │
         ┌─────────▼──────────┐       │
         │      RUNNING       │       │
         └───┬─────────────┬──┘       │
             │             │           │
     success │             │ failure   │
             │             │           │
   ┌─────────▼───┐  ┌─────▼──────┐   │
   │  COMPLETED  │  │   FAILED   ├───►│
   └─────────────┘  └─────┬──────┘   │
                           │           │
                           │ retry     │
                    ┌──────▼───────┐   │
                    │   RETRYING   ├───┘
                    └──────────────┘
```

---

## 6. Cross-Cutting Concerns

### 6.1 Rate Limiting

- **Algorithm:** Token bucket (Bucket4j)
- **Limit:** 10 requests/sec per user (identified by JWT subject)
- **Response on exceed:** HTTP 429 Too Many Requests

### 6.2 Circuit Breaker

- **Library:** Resilience4j
- **Config:**
  - Failure threshold: 50% (5 out of last 10 calls)
  - Wait in OPEN: 30 seconds
  - Permitted calls in HALF_OPEN: 3

### 6.3 Caching

- **Tool:** Redis (Spring Data Redis)
- **Strategy:** Cache-aside with event-driven invalidation
- **Cached:** Dashboard metrics, workflow lists
- **TTL:** 24 hours

### 6.4 Logging & Monitoring

- **Logging:** SLF4J + Logback (structured JSON logs)
- **Metrics:** Spring Actuator + Micrometer
- **Health:** `/actuator/health` endpoint

---

## 7. Security Architecture

```
Request → Rate Limit Filter → JWT Filter → Authorization → Controller
```

| Layer | Mechanism |
|-------|-----------|
| Transport | HTTPS (TLS 1.3) |
| Authentication | JWT (HS256, 24h expiry) |
| Password | BCrypt (strength 12) |
| Authorization | @PreAuthorize role checks |
| Input validation | Bean Validation (@Valid) |

---

## 8. Deployment Architecture

```
┌────────────────────────────────────────┐
│           Docker Compose               │
│                                        │
│  ┌──────────┐  ┌──────┐  ┌──────────┐ │
│  │ WAE App  │  │Redis │  │PostgreSQL│ │
│  │ :8080    │  │:6379 │  │  :5432   │ │
│  └──────────┘  └──────┘  └──────────┘ │
└────────────────────────────────────────┘
```

**Profiles:**
- `dev` — H2 in-memory, no Redis
- `docker` — Full stack with Postgres + Redis
- `prod` — Production config (future)

---

## 9. Technology Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Architecture | Modular Monolith | Showcases clean architecture without infra overhead |
| Async | Spring @Async + ThreadPool | Simple, Spring-native, no external queue needed |
| Retry | Spring Retry | Annotation-driven, exponential backoff built-in |
| Circuit Breaker | Resilience4j | Industry standard, lightweight |
| Rate Limiting | Bucket4j | Token bucket algorithm, Redis-backed for distributed |
| Cache | Redis + Spring Cache | Fast, supports TTL, pub/sub for invalidation |
| DB Migration | Flyway | Version-controlled schema evolution |
| Build | Gradle (multi-module) | Better multi-module support than Maven |
| API Docs | SpringDoc OpenAPI | Auto-generated Swagger UI |
