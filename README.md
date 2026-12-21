# Event Registration System

A modular, concurrent **University Technical Conference Event Registration System** built with **Java 17** and **Apache Maven**, applying clean architecture, asynchronous **Producer-Consumer** processing (`BlockingQueue`, `ExecutorService`, `CompletableFuture`), thread-safe session capacity enforcement (`Semaphore` + `ReentrantLock`), **Test-Driven Development (Red-Green-Refactor)**, automated static code quality analysis (**SonarQube**, **SpotBugs**, **PMD**, **JaCoCo**), and **GitHub Actions CI/CD**.

---

## 1. System Architecture & Modular Design

The system is structured as a **multi-module Maven project** enforcing **high cohesion** and **low coupling** through interface boundaries:

| Maven Module | Package | Responsibility | Internal Dependencies |
| :--- | :--- | :--- | :--- |
| `session-management` | `com.conference.session` | Session lifecycle and thread-safe seat capacity control (`Session`, `SessionManager`, `InMemorySessionManager`) | *None* |
| `registration-records` | `com.conference.records` | Immutable registration records, status transitions, and thread-safe audit querying (`RegistrationRecord`, `RecordStore`, `InMemoryRecordStore`) | *None* |
| `participant-registration` | `com.conference.registration` | Participant validation, asynchronous Producer-Consumer queue, worker thread pool, `CompletableFuture` pipelines, duplicate guard, and demo runner | `SessionManager` & `RecordStore` interfaces |

```mermaid
flowchart LR
    Caller["Concurrent Participants / Callers"] -->|"registerAsync / cancelRegistrationAsync"| Service["EventRegistrationService"]
    Service --> Producer["RegistrationProducer"]
    Producer -->|"offer(QueuedRegistrationTask)"| Queue["LinkedBlockingQueue"]
    Queue -->|"take()"| Pool["ExecutorService Consumer Pool\n(RegistrationConsumer x N)"]
    Pool --> Processor["RegistrationProcessor"]
    Processor -->|"Interface"| SM["SessionManager\n(session-management)"]
    Processor -->|"Interface"| RS["RecordStore\n(registration-records)"]
    SM --> Sem["Fair Semaphore + ReentrantLock"]
```

---

## 2. Concurrency & Asynchronous Processing

- **Producer-Consumer Architecture**: `RegistrationProducer` wraps incoming `RegistrationRequest` and cancellation tasks with a `CompletableFuture<RegistrationResult>` and places them onto a bounded `LinkedBlockingQueue`. `RegistrationConsumer` tasks pull from the queue until receiving a graceful shutdown poison pill.
- **Thread Pools (`ExecutorService`)**: Fixed-size named worker thread pool (`registration-consumer-*`) processes queued requests concurrently.
- **Asynchronous Pipelines (`CompletableFuture`)**:
  - `registerAsync(Participant, sessionId)` returns `CompletableFuture<RegistrationResult>`.
  - `registerForMultipleSessionsAsync(Participant, List<String>)` fans out requests across sessions and aggregates outcomes non-blockingly via `CompletableFuture.allOf(...)`.
  - `cancelRegistrationAsync(participantId, sessionId)` asynchronously cancels a booking and reclaims capacity.
- **Capacity & Duplicate Synchronization**:
  - Each `Session` guards available seats using a fair `Semaphore(capacity, true)` paired with a `ReentrantLock` so seat reservations **never exceed capacity** and seat releases remain strictly bounded (`0 <= reserved <= capacity`).
  - `RegistrationProcessor` uses striped per-`(participantId, sessionId)` `ReentrantLock` instances so simultaneous duplicate requests from the same participant are serialized without blocking unrelated participants or consuming extra `Semaphore` permits.

---

## 3. Developer Testing, TDD (Red-Green-Refactor) & Code Quality

### Red-Green-Refactor TDD Feature Cycle (`feature/tdd-cancellation-reclaim`)
Asynchronous registration cancellation and seat capacity reclamation was developed using strict **Red-Green-Refactor**:
1. **RED** (`test(tdd-red)`): Authored `RegistrationCancellationTddTest` verifying capacity reclamation on a full session, re-registration after cancellation, and exceptional completion on unknown bookings — confirmed test suite failure against unimplemented stub.
2. **GREEN** (`feat(tdd-green)`): Routed cancellation tasks through the Producer-Consumer queue and implemented `RegistrationProcessor.cancel(...)` to transition record state to `CANCELLED` and release the session `Semaphore` permit — all 18 tests passed.
3. **REFACTOR** (`refactor(tdd-refactor)`): Extracted `withParticipantSessionLock(...)` and `confirmSeatWithRollbackGuard(...)` in `RegistrationProcessor` to remove lock-striping duplication while keeping all tests green.

### JUnit 5 Test Coverage
- **Valid Registrations**: Single-session and multi-session `CompletableFuture` registration workflows (`EventRegistrationServiceTest`).
- **Duplicate Registrations**: Sequential and 12-way simultaneous duplicate blasts verifying exactly 1 `CONFIRMED` and 11 `REJECTED_DUPLICATE` without leaking seat permits.
- **Session Capacity Limits**: 64-thread seat contention (`SessionTest`) and 50-participant concurrent burst against a 5-seat session (`EventRegistrationServiceTest`).
- **Cancellation & Seat Reclaim**: Full-session seat release and participant re-registration (`RegistrationCancellationTddTest`).

### Static Analysis & Code Quality Tools
- **SpotBugs** (`spotbugs-maven-plugin`, effort `Max`) & **PMD** (`maven-pmd-plugin`, JDK 17 rulesets) execute automatically during `mvn verify`.
- **JaCoCo** (`jacoco-maven-plugin`) generates XML & HTML code coverage reports under `target/site/jacoco/` for every module.
- **SonarQube / SonarCloud** (`sonar-maven-plugin` + `sonar-project.properties`) is preconfigured for `mvn sonar:sonar`.

#### Code Quality Issues Identified & Remediated
| Tool | Rule / Bug Code | Location | Issue Identified | Resolution Applied |
| :--- | :--- | :--- | :--- | :--- |
| SpotBugs | `CT_CONSTRUCTOR_THROW` (Medium) | `EventRegistrationService` constructors | Non-final class throwing `IllegalArgumentException` in constructor leaves partially initialized instance vulnerable to finalizer attacks (SEI CERT `OBJ11-J`). | Marked `EventRegistrationService`, `RegistrationProducer`, `RegistrationProcessor`, and `RegistrationConsumer` as `final` classes so subclasses cannot attach finalizers. |

---

## 4. Build, Test & Run Commands

```bash
# 1. Compile and run all JUnit 5 unit & concurrency tests
mvn clean test

# 2. Run full verification (JUnit 5 + JaCoCo Coverage + SpotBugs + PMD + Executable JAR packaging)
mvn clean verify

# 3. Run the Concurrent Registration Demonstration
java -jar participant-registration/target/event-registration-demo.jar

# 4. Run SonarQube analysis (with a local SonarQube server or SonarCloud token)
mvn sonar:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=<YOUR_SONAR_TOKEN>
```

### Sample Concurrent Registration Demo Output
```text
==================================================================
   UNIVERSITY TECHNICAL CONFERENCE - CONCURRENT REGISTRATION DEMO 
==================================================================

--- Session Capacity Status After Concurrent Burst ---
  SES-AI     | Generative AI Systems        | Reserved: 5/5 | Available: 0
  SES-CLOUD  | Cloud-Native Microservices   | Reserved: 4/4 | Available: 0
  SES-SEC    | Zero-Trust DevSecOps         | Reserved: 3/3 | Available: 0

--- Registration Records Summary ---
  Total Requests Processed : 39
  CONFIRMED                : 12
  REJECTED_SESSION_FULL    : 26
  CANCELLED                : 0
  REJECTED_INVALID_SESSION : 0
  REJECTED_DUPLICATE       : 1
==================================================================
```

---

## 5. CI/CD Pipeline & Version Control

- **GitHub Actions** ([.github/workflows/ci.yml](.github/workflows/ci.yml)) triggers automatically on every `push` and `pull_request` to `main` and feature branches:
  1. Sets up Temurin JDK 17 with Maven dependency caching.
  2. Executes `mvn -B clean verify` (compilation, JUnit 5 tests, JaCoCo coverage, SpotBugs, PMD, shaded JAR packaging).
  3. Runs `event-registration-demo.jar` as an automated concurrent runtime smoke test.
  4. Runs SonarQube/SonarCloud analysis when `SONAR_TOKEN` is present.
  5. Uploads Surefire, JaCoCo, SpotBugs, and PMD reports as workflow artifacts.
- **Collaborative Branching History**: Developed across feature branches (`feature/session-management`, `feature/registration-records`, `feature/async-producer-consumer`, `feature/tdd-cancellation-reclaim`, `ci/quality-and-github-actions`) merged via `--no-ff` commits into `main`.
