# Workflow Analytics Engine (WAE)

A modular monolith backend platform for asynchronous workflow orchestration with analytics, monitoring, and failure management.

## Tech Stack
- Java 17, Spring Boot 3.3
- PostgreSQL 15, Redis 7
- Resilience4j, Spring Retry, Bucket4j
- Flyway, Docker Compose

## Project Structure
```
wae/
├── wae-common/      # Shared DTOs, enums, exceptions, events
├── wae-auth/        # JWT authentication & authorization
├── wae-workflow/    # Workflow CRUD & state management
├── wae-execution/   # Async execution, retry, circuit breaker
├── wae-analytics/   # Dashboard metrics & Redis caching
├── wae-app/         # Bootstrap, config, rate limiting
└── docs/            # BRD, HLD, LLD, diagrams
```

## Quick Start

### Prerequisites
- Java 17+
- Docker & Docker Compose

### Run with Docker Compose
```bash
docker-compose up --build
```

### Run locally (requires Postgres + Redis running)
```bash
./gradlew :wae-app:bootRun
```

### Build
```bash
./gradlew compileJava        # Compile only
./gradlew :wae-app:bootJar   # Build fat JAR
```

## API Endpoints

| Method | Endpoint | Auth |
|--------|----------|------|
| POST | `/auth/signup` | Public |
| POST | `/auth/login` | Public |
| POST | `/workflow` | USER |
| GET | `/workflow/{id}` | USER |
| GET | `/workflow` | USER |
| POST | `/workflow/{id}/execute` | USER |
| POST | `/workflow/{id}/retry` | USER |
| GET | `/dashboard` | ADMIN |
| GET | `/metrics` | ADMIN |

## Backend Concepts Demonstrated
- Modular Monolith Architecture
- JWT Stateless Authentication
- Role-Based Access Control
- Asynchronous Processing (Thread Pool)
- Retry with Exponential Backoff
- Circuit Breaker Pattern
- Event-Driven Architecture
- Redis Caching with TTL
- Rate Limiting (Token Bucket)
- Database Migrations (Flyway)
- Optimistic Locking
- Global Exception Handling
