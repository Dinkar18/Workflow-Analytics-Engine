# Low Level Design (LLD)
## Workflow Analytics Engine (WAE)

**Version:** 1.0  
**Date:** 2026-06-23

---

## 1. Project Structure

```
wae/
├── build.gradle                    # Root build file
├── settings.gradle                 # Module includes
├── docker-compose.yml
├── docs/
├── wae-common/
│   └── src/main/java/com/wae/common/
│       ├── dto/
│       │   ├── ApiResponse.java
│       │   └── ErrorResponse.java
│       ├── exception/
│       │   ├── GlobalExceptionHandler.java
│       │   ├── ResourceNotFoundException.java
│       │   ├── BusinessException.java
│       │   └── RateLimitExceededException.java
│       ├── event/
│       │   ├── WorkflowExecutionStartedEvent.java
│       │   ├── WorkflowCompletedEvent.java
│       │   └── WorkflowFailedEvent.java
│       └── enums/
│           ├── WorkflowStatus.java
│           └── Role.java
├── wae-auth/
│   └── src/main/java/com/wae/auth/
│       ├── controller/AuthController.java
│       ├── service/AuthService.java
│       ├── service/JwtService.java
│       ├── entity/User.java
│       ├── repository/UserRepository.java
│       ├── dto/SignupRequest.java
│       ├── dto/LoginRequest.java
│       ├── dto/AuthResponse.java
│       ├── config/SecurityConfig.java
│       └── filter/JwtAuthenticationFilter.java
├── wae-workflow/
│   └── src/main/java/com/wae/workflow/
│       ├── controller/WorkflowController.java
│       ├── service/WorkflowService.java
│       ├── entity/Workflow.java
│       ├── repository/WorkflowRepository.java
│       ├── dto/WorkflowRequest.java
│       ├── dto/WorkflowResponse.java
│       └── mapper/WorkflowMapper.java
├── wae-execution/
│   └── src/main/java/com/wae/execution/
│       ├── service/ExecutionService.java
│       ├── worker/WorkflowWorker.java
│       ├── retry/RetryConfig.java
│       ├── circuit/CircuitBreakerConfig.java
│       ├── entity/WorkflowTask.java
│       ├── repository/WorkflowTaskRepository.java
│       └── event/ExecutionEventPublisher.java
├── wae-analytics/
│   └── src/main/java/com/wae/analytics/
│       ├── controller/DashboardController.java
│       ├── service/AnalyticsService.java
│       ├── listener/ExecutionEventListener.java
│       ├── dto/DashboardResponse.java
│       └── config/CacheConfig.java
└── wae-app/
    └── src/main/java/com/wae/
        ├── WaeApplication.java
        └── config/
            ├── AsyncConfig.java
            ├── RateLimitConfig.java
            └── AppConfig.java
```

---

## 2. Database Schema (DDL)

### 2.1 Users Table

```sql
CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at  TIMESTAMP NOT NULL DEFAULT NOW(),
    
    CONSTRAINT chk_role CHECK (role IN ('ADMIN', 'USER'))
);

CREATE INDEX idx_users_email ON users(email);
```

### 2.2 Workflows Table

```sql
CREATE TABLE workflows (
    id           BIGSERIAL PRIMARY KEY,
    workflow_id  VARCHAR(36) NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    user_id      BIGINT NOT NULL REFERENCES users(id),
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    version      INTEGER NOT NULL DEFAULT 0,
    
    CONSTRAINT chk_status CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED','RETRYING'))
);

CREATE INDEX idx_workflows_user_id ON workflows(user_id);
CREATE INDEX idx_workflows_status ON workflows(status);
```

### 2.3 Workflow Tasks Table

```sql
CREATE TABLE workflow_tasks (
    id              BIGSERIAL PRIMARY KEY,
    task_id         VARCHAR(36) NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    workflow_id     BIGINT NOT NULL REFERENCES workflows(id),
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    retry_count     INTEGER NOT NULL DEFAULT 0,
    max_retries     INTEGER NOT NULL DEFAULT 3,
    execution_time  BIGINT,  -- milliseconds
    error_message   TEXT,
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    
    CONSTRAINT chk_task_status CHECK (status IN ('PENDING','RUNNING','COMPLETED','FAILED','RETRYING'))
);

CREATE INDEX idx_tasks_workflow_id ON workflow_tasks(workflow_id);
CREATE INDEX idx_tasks_status ON workflow_tasks(status);
```

---

## 3. Entity Classes

### 3.1 User Entity

```java
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.USER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
```

### 3.2 Workflow Entity

```java
@Entity
@Table(name = "workflows")
public class Workflow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_id", nullable = false, unique = true)
    private String workflowId = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkflowStatus status = WorkflowStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Version
    private Integer version; // Optimistic locking
}
```

### 3.3 WorkflowTask Entity

```java
@Entity
@Table(name = "workflow_tasks")
public class WorkflowTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false, unique = true)
    private String taskId = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id", nullable = false)
    private Workflow workflow;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkflowStatus status = WorkflowStatus.PENDING;

    @Column(name = "retry_count")
    private int retryCount = 0;

    @Column(name = "max_retries")
    private int maxRetries = 3;

    @Column(name = "execution_time")
    private Long executionTime; // milliseconds

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
```

---

## 4. API Specifications

### 4.1 Auth APIs

#### POST /auth/signup

```java
// Request
public record SignupRequest(
    @NotBlank @Email String email,
    @NotBlank @Size(min = 8) String password
) {}

// Response: 201 Created
public record AuthResponse(
    String token,
    String email,
    String role
) {}

// Errors: 409 Conflict (email exists)
```

#### POST /auth/login

```java
// Request
public record LoginRequest(
    @NotBlank String email,
    @NotBlank String password
) {}

// Response: 200 OK → AuthResponse
// Errors: 401 Unauthorized
```

### 4.2 Workflow APIs

#### POST /workflow

```java
// Request
public record WorkflowRequest(
    @NotBlank @Size(max = 255) String title,
    @Size(max = 2000) String description
) {}

// Response: 201 Created
public record WorkflowResponse(
    String workflowId,
    String title,
    String description,
    String status,
    LocalDateTime createdAt
) {}
```

#### GET /workflow/{id}

```
Response: 200 OK → WorkflowResponse
Errors: 404 Not Found
```

#### GET /workflow

```
Query Params: page (default 0), size (default 20)
Response: 200 OK → Page<WorkflowResponse>
```

#### POST /workflow/{id}/execute

```
Response: 202 Accepted
{
  "taskId": "TASK-UUID",
  "workflowId": "WF-UUID",
  "status": "RUNNING"
}
Errors: 409 Conflict (already running)
```

#### POST /workflow/{id}/retry

```
Response: 202 Accepted
Precondition: workflow status must be FAILED
Errors: 400 Bad Request (not in FAILED state)
```

### 4.3 Analytics APIs

#### GET /dashboard

```java
public record DashboardResponse(
    long totalWorkflows,
    long completedWorkflows,
    long failedWorkflows,
    long runningWorkflows,
    double avgProcessingTimeMs,
    double successRate
) {}
```

---

## 5. Service Layer Logic

### 5.1 AuthService

```java
public class AuthService {
    
    public AuthResponse signup(SignupRequest request) {
        // 1. Check if email already exists → throw 409
        // 2. Encode password with BCrypt
        // 3. Save user with role=USER
        // 4. Generate JWT token
        // 5. Return AuthResponse
    }
    
    public AuthResponse login(LoginRequest request) {
        // 1. Find user by email → throw 401 if not found
        // 2. Verify password with BCrypt
        // 3. Generate JWT token
        // 4. Return AuthResponse
    }
}
```

### 5.2 ExecutionService

```java
public class ExecutionService {

    @Async("workflowExecutor")
    public void executeWorkflow(Long workflowId) {
        // 1. Fetch workflow, set status = RUNNING
        // 2. Create WorkflowTask record
        // 3. Record startedAt timestamp
        // 4. Execute workflow logic (simulated processing)
        // 5. On success: status=COMPLETED, record executionTime, publish event
        // 6. On failure: delegate to RetryHandler
    }

    @Retryable(
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public void executeWithRetry(WorkflowTask task) {
        // Wrapped in circuit breaker
        // Throws exception on failure → Spring Retry handles backoff
    }
}
```

### 5.3 AnalyticsService

```java
public class AnalyticsService {

    @Cacheable(value = "dashboard", key = "'metrics'")
    public DashboardResponse getDashboard() {
        long total = workflowRepo.count();
        long completed = workflowRepo.countByStatus(COMPLETED);
        long failed = workflowRepo.countByStatus(FAILED);
        long running = workflowRepo.countByStatus(RUNNING);
        Double avgTime = taskRepo.findAverageExecutionTime();
        double successRate = total > 0 ? (double) completed / total * 100 : 0;
        return new DashboardResponse(total, completed, failed, running, avgTime, successRate);
    }

    @CacheEvict(value = "dashboard", allEntries = true)
    @EventListener
    public void onWorkflowCompleted(WorkflowCompletedEvent event) {
        // Cache invalidated, next call will recompute
    }
}
```

---

## 6. Configuration Details

### 6.1 Async Thread Pool

```java
@Configuration
@EnableAsync
public class AsyncConfig {
    
    @Bean("workflowExecutor")
    public TaskExecutor workflowExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("wf-exec-");
        executor.setRejectedExecutionHandler(new CallerRunsPolicy());
        return executor;
    }
}
```

### 6.2 Circuit Breaker

```java
@Bean
public CircuitBreakerConfig circuitBreakerConfig() {
    return CircuitBreakerConfig.custom()
        .failureRateThreshold(50)
        .slidingWindowSize(10)
        .waitDurationInOpenState(Duration.ofSeconds(30))
        .permittedNumberOfCallsInHalfOpenState(3)
        .build();
}
```

### 6.3 Rate Limiting Filter

```java
public class RateLimitFilter extends OncePerRequestFilter {
    // Per-user bucket: 10 tokens, refill 10/second
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    
    @Override
    protected void doFilterInternal(request, response, chain) {
        String userId = extractUserId(request);
        Bucket bucket = buckets.computeIfAbsent(userId, this::createBucket);
        
        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(429);
            response.getWriter().write("{\"error\":\"Rate limit exceeded\"}");
        }
    }
    
    private Bucket createBucket(String userId) {
        return Bucket.builder()
            .addLimit(Bandwidth.classic(10, Refill.greedy(10, Duration.ofSeconds(1))))
            .build();
    }
}
```

### 6.4 JWT Service

```java
public class JwtService {
    private static final long EXPIRATION = 86400000; // 24 hours
    
    public String generateToken(User user) {
        return Jwts.builder()
            .setSubject(user.getEmail())
            .claim("role", user.getRole().name())
            .setIssuedAt(new Date())
            .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION))
            .signWith(getSigningKey(), SignatureAlgorithm.HS256)
            .compact();
    }
    
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }
    
    public boolean isTokenValid(String token, UserDetails userDetails) {
        return extractEmail(token).equals(userDetails.getUsername()) 
            && !isTokenExpired(token);
    }
}
```

---

## 7. Event System

### Event Classes

```java
// Base event
public abstract class WorkflowEvent extends ApplicationEvent {
    private final String workflowId;
    private final String taskId;
}

// Published when execution starts
public class WorkflowExecutionStartedEvent extends WorkflowEvent { }

// Published on successful completion
public class WorkflowCompletedEvent extends WorkflowEvent {
    private final long executionTimeMs;
}

// Published on terminal failure (retries exhausted)
public class WorkflowFailedEvent extends WorkflowEvent {
    private final String errorMessage;
    private final int totalRetries;
}
```

### Event Flow

```
ExecutionService
    │
    ├── publish(WorkflowExecutionStartedEvent)
    │       └── AnalyticsListener.onStarted() → update running count
    │
    ├── publish(WorkflowCompletedEvent)
    │       └── AnalyticsListener.onCompleted() → evict cache
    │
    └── publish(WorkflowFailedEvent)
            └── AnalyticsListener.onFailed() → evict cache
```

---

## 8. Error Handling

### Global Exception Handler

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(ResourceNotFoundException ex) {
        return new ErrorResponse(404, ex.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
            .map(e -> e.getField() + ": " + e.getDefaultMessage())
            .collect(Collectors.joining(", "));
        return new ErrorResponse(400, message, LocalDateTime.now());
    }

    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ErrorResponse handleRateLimit(RateLimitExceededException ex) {
        return new ErrorResponse(429, "Rate limit exceeded", LocalDateTime.now());
    }
}
```

### Standard Error Response

```json
{
  "status": 404,
  "message": "Workflow not found with id: WF123",
  "timestamp": "2026-06-23T12:00:00"
}
```

---

## 9. Security Filter Chain

```
Request
  │
  ▼
RateLimitFilter (10 req/sec per user)
  │
  ▼
JwtAuthenticationFilter
  │ ├── Extract token from Authorization header
  │ ├── Validate signature + expiry
  │ └── Set SecurityContext with UserDetails
  │
  ▼
AuthorizationFilter (@PreAuthorize checks)
  │
  ▼
Controller
```

### Endpoint Security Rules

```java
.requestMatchers("/auth/**").permitAll()
.requestMatchers("/actuator/health").permitAll()
.requestMatchers("/dashboard/**", "/metrics/**").hasRole("ADMIN")
.anyRequest().authenticated()
```

---

## 10. Redis Cache Configuration

```java
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofHours(24))
            .serializeValuesWith(
                SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer())
            );

        return RedisCacheManager.builder(factory)
            .cacheDefaults(config)
            .withCacheConfiguration("dashboard", config)
            .build();
    }
}
```

---

## 11. Application Properties

```yaml
# application.yml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/wae
    username: wae_user
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
  flyway:
    enabled: true
  data:
    redis:
      host: localhost
      port: 6379

jwt:
  secret: ${JWT_SECRET}
  expiration: 86400000

workflow:
  executor:
    core-pool-size: 5
    max-pool-size: 10
    queue-capacity: 50
  retry:
    max-attempts: 3
    initial-delay: 1000
    multiplier: 2

resilience4j:
  circuitbreaker:
    instances:
      workflowExecution:
        failureRateThreshold: 50
        slidingWindowSize: 10
        waitDurationInOpenState: 30s
        permittedNumberOfCallsInHalfOpenState: 3
```

---

## 12. Docker Compose

```yaml
version: '3.8'
services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_PASSWORD=wae_pass
      - JWT_SECRET=your-256-bit-secret
    depends_on:
      - postgres
      - redis

  postgres:
    image: postgres:15-alpine
    ports:
      - "5432:5432"
    environment:
      POSTGRES_DB: wae
      POSTGRES_USER: wae_user
      POSTGRES_PASSWORD: wae_pass
    volumes:
      - pgdata:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

volumes:
  pgdata:
```
