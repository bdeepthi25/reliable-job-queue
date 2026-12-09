# Reliable Job Queue with Dead Letter Recovery
## Unified 21-Day Roadmap

**Rule:** The daily schedule is the source of truth. Weeks divide the 21 days into groups of seven. Phases group related development tasks. Every day belongs to exactly one phase.

---

# Week 1 – Core Job Queue

**Goal:** Build the basic job management and asynchronous processing foundation.

| Day | Development task | Concepts |
|---|---|---|
| 1 | Architecture and Maven project setup | Layered architecture |
| 2 | Entities, enums, DTOs and database schema | JPA, entity lifecycle |
| 3 | Job submission API | REST, validation |
| 4 | Job retrieval and pagination | SQL, indexes |
| 5 | Worker pool foundation | ExecutorService, ThreadPoolTaskExecutor |
| 6 | Job claiming | Transactions, PostgreSQL SKIP LOCKED |
| 7 | Integration tests | JUnit, Mockito, Testcontainers |

**Week 1 deliverable:** A job queue foundation with tested job submission and concurrent job claiming.

### Phase 1 – Project Foundation and Data Model
**Days 1–2**

- Design the application architecture.
- Set up the Spring Boot Maven project.
- Configure Java and PostgreSQL.
- Create entities, enums, DTOs and database schema.
- Configure JPA repositories and persistence.

### Phase 2 – Job Management APIs
**Days 3–4**

- Implement job submission.
- Implement job retrieval.
- Implement job listing and pagination.
- Add validation and exception handling.
- Implement cancellation and API documentation.

### Phase 3 – Asynchronous Processing Foundation
**Days 5–6**

- Understand ExecutorService and ThreadPoolTaskExecutor.
- Configure the worker pool.
- Implement job claiming.
- Use PostgreSQL FOR UPDATE SKIP LOCKED.
- Prepare concurrent job processing.

### Phase 4 – Integration Testing
**Day 7**

- Write integration tests.
- Test database persistence.
- Test concurrent job claiming.
- Verify that multiple workers do not claim the same job.

**Week 1 verification:** Submit 20 jobs and verify that concurrent workers claim different jobs.

---

# Week 2 – Reliability and Recovery

**Goal:** Make job execution resilient to failures.

| Day | Development task | Concepts |
|---|---|---|
| 8 | Job failure handling | Exception handling |
| 9 | Retry mechanism | Retry policies |
| 10 | Exponential backoff | Algorithms, scheduling |
| 11 | Dead Letter Queue | Failure isolation |
| 12 | Manual replay API | Recovery workflows |
| 13 | Idempotency | Duplicate prevention |
| 14 | Worker crash recovery | Leases, visibility timeout |

**Week 2 deliverable:** Jobs can recover from temporary failures, and permanently failed jobs can be inspected and replayed.

### Phase 5 – Failure Handling and Retry
**Days 8–10**

- Handle execution failures.
- Record execution exceptions.
- Implement retry policies and maximum attempts.
- Implement exponential backoff.
- Schedule failed jobs for retry.
- Maintain execution history.

### Phase 6 – Dead Letter Queue and Replay
**Days 11–12**

- Identify jobs that exceed maximum retry attempts.
- Implement DEAD status.
- Implement Dead Letter Queue APIs.
- Retrieve permanently failed jobs.
- Implement manual replay and recovery history.

### Phase 7 – Idempotency and Worker Recovery
**Days 13–15**

- Implement idempotency keys.
- Prevent duplicate submissions and business effects.
- Implement worker leases.
- Detect expired locks and recover jobs after worker crashes.
- Handle graceful shutdown.

**Note:** Day 15 completes the worker recovery phase and graceful shutdown work.

**Week 2 verification:** Simulate failures, exhaust retries, restart workers and replay dead jobs.

---

# Week 3 – Production Readiness

**Goal:** Prepare the application for deployment, demonstration and interviews.

| Day | Development task | Concepts |
|---|---|---|
| 15 | Graceful shutdown | Application lifecycle |
| 16 | Monitoring with Actuator | Health and metrics |
| 17 | Performance and SQL tuning | Indexes, EXPLAIN |
| 18 | Docker Compose | Container networking |
| 19 | End-to-end testing | Integration testing |
| 20 | README and architecture documentation | Technical documentation |
| 21 | GitHub release and mock interview | System design explanation |

### Phase 8 – Monitoring and Performance
**Days 16–17**

- Integrate Spring Boot Actuator.
- Configure health endpoints.
- Monitor execution statistics, queue depth and failed jobs.
- Optimize database queries and review indexes.

### Phase 9 – Docker and End-to-End Testing
**Days 18–19**

- Create Dockerfile and Docker Compose configuration.
- Containerize Spring Boot and PostgreSQL.
- Test application startup and shutdown.
- Test concurrent processing, retries, DLQ recovery and worker crashes.

### Phase 10 – Documentation and Interview Readiness
**Days 20–21**

- Create the project README.
- Document architecture, schema and API endpoints.
- Add setup and execution instructions.
- Review code quality.
- Publish the GitHub release.
- Prepare project-based interview questions.

**Final deliverable:** A documented, containerized, reliable job queue with retry, dead-letter recovery and worker recovery capabilities.

---

## Final rules for following this roadmap

1. Follow the daily schedule in numerical order.
2. Never treat a phase as an additional set of days.
3. A phase is simply a group of related daily tasks.
4. Complete and verify each day's work before moving forward.
5. Do not mark a phase complete until all its tasks and deliverables are verified.
6. Keep the original project requirements; do not skip tasks just to finish a day.
