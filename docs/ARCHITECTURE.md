# Architecture — Intelligent Detector System (IDS)

> High-level and technical reference for the IDS platform. Start here to understand
> *what* the system does, *how data flows*, and *how the code is organised*.

---

## 1. Overview

IDS monitors rooms in real time. Each room has a detector that reports temperature,
humidity, motion, and device health to a central hub (this Spring Boot application).
The system:

1. **Ingests** raw readings over a REST API and stores them.
2. **Processes** each reading asynchronously through a message queue.
3. **Analyses** it with an AI engine: predicts the next temperature, classifies a
   status (NORMAL / WARNING / DANGER), and diagnoses a likely cause.
4. **Stores** the analysis as a report.
5. **Alerts** immediately on critical conditions.
6. **Visualises** everything on a live dashboard that updates over WebSocket.

The value: early detection, less manual monitoring, faster decisions — for smart
buildings, industrial sites, and energy management.

---

## 2. System context

```mermaid
flowchart LR
    SIM["Python sensor simulator<br/>(or real detectors)"]
    subgraph APP["IDS — Spring Boot application"]
        API["REST API"]
        CORE["Ingestion · Queue · AI · Analysis"]
        WS["WebSocket / STOMP"]
        UI["Thymeleaf dashboard"]
    end
    DB[("PostgreSQL")]
    MQ[("RabbitMQ")]
    LLM["OpenAI API<br/>(optional)"]

    SIM -->|HTTP POST readings| API
    API --> CORE
    CORE --> DB
    CORE --> MQ
    CORE -.optional.-> LLM
    CORE --> WS
    WS --> UI
    UI -->|REST snapshot| API
```

---

## 3. Component architecture

```mermaid
flowchart TD
    SIM["Sensor simulator"] -->|"POST /api/v1/readings"| RC["ReadingController"]
    RC --> ING["IngestionService"]
    ING -->|save raw reading| DB[("PostgreSQL")]
    ING -. "after commit (event)" .-> PROD["ReadingProducer"]
    PROD -->|publish readingId| MQ[("RabbitMQ queue")]
    MQ --> CONS["ReadingConsumer (worker)"]
    CONS --> AN["AnalysisService"]
    AN -->|load last N readings| DB
    AN --> AISVC{"AiAnalysisService"}
    AISVC --> LOCAL["LocalStatisticalEngine<br/>(default)"]
    AISVC --> OPENAI["OpenAiEngine<br/>(optional)"]
    AN -->|save analysis report| DB
    AN -. "after commit (event)" .-> PUB["DashboardSocketPublisher"]
    AN -. "after commit (event)" .-> NOTIF["NotificationService"]
    PUB -->|"STOMP /topic/rooms"| BROWSER["Dashboard"]
    NOTIF -->|"STOMP /topic/alerts (if DANGER)"| BROWSER
    BROWSER -->|"GET /api/v1/dashboard/rooms"| DASHAPI["DashboardApiController"]
    DASHAPI --> DB
```

Key idea: the HTTP request returns immediately (`202 Accepted`) after the raw reading
is stored; all heavy work (AI analysis) happens off the request thread, driven by the
queue. This keeps ingestion fast and the system scalable.

---

## 4. End-to-end processing flow

```mermaid
sequenceDiagram
    autonumber
    participant S as Simulator
    participant C as ReadingController
    participant I as IngestionService
    participant DB as PostgreSQL
    participant Q as RabbitMQ
    participant W as ReadingConsumer
    participant A as AnalysisService
    participant E as AiAnalysisService
    participant UI as Dashboard (STOMP)

    S->>C: POST /api/v1/readings
    C->>I: ingest(request)
    I->>DB: upsert Room, save SensorReading
    I-->>Q: (AFTER_COMMIT) publish readingId
    C-->>S: 202 Accepted {status: received}

    Q->>W: ReadingMessage(readingId)
    W->>A: processReading(id)
    A->>DB: load reading + last N readings (history)
    A->>E: analyze(current, history)
    E-->>A: AiResult(predicted, status, cause, diagnosis, confidence, report)
    A->>DB: save TemperatureAnalysis
    A-->>UI: (AFTER_COMMIT) push /topic/rooms
    A-->>UI: (AFTER_COMMIT) push /topic/alerts  [only if DANGER]
```

**Why "after commit"?** Both the queue publish and the WebSocket broadcast are fired
from `@TransactionalEventListener(AFTER_COMMIT)` listeners. This guarantees the worker
can always load the row, and the dashboard only ever sees committed data — never a
value from a transaction that later rolled back.

---

## 5. Layered design

The code follows a strict layering (controllers → services → repositories), with DTOs
at the boundary so JPA entities never leak out of the service layer.

```
ma.supmti.ids
├── config/        AppProperties, RabbitMQConfig, WebSocketConfig, AsyncConfig, OpenApiConfig
├── domain/
│   ├── entity/    Room, SensorReading, TemperatureAnalysis        (JPA entities)
│   └── enums/     RoomStatus (NORMAL/WARNING/DANGER), DeviceHealth (OK/DEGRADED/FAULT)
├── repository/    RoomRepository, SensorReadingRepository, TemperatureAnalysisRepository
├── dto/           ReadingRequest, ReadingAck, AnalysisResponse, RoomHeatDto, ApiError
├── mapper/        AnalysisMapper                                   (MapStruct: entity → DTO)
├── service/
│   ├── ingestion/ IngestionService, ReadingPersistedEvent, ReadingDispatchListener
│   ├── analysis/  AnalysisService, AnalysisQueryService, AnalysisStoredEvent, AnalysisBroadcastListener
│   ├── ai/        AiAnalysisService, LocalStatisticalEngine, OpenAiEngine, AiResult
│   ├── notify/    NotificationService
│   └── room/      RoomService
├── messaging/     ReadingMessage, ReadingProducer, ReadingConsumer
├── web/
│   ├── rest/      ReadingController, DashboardApiController
│   ├── view/      DashboardViewController                          (serves Thymeleaf)
│   └── ws/        DashboardSocketPublisher                         (STOMP push)
└── exception/     GlobalExceptionHandler, ResourceNotFoundException
```

| Layer | Responsibility |
|-------|----------------|
| **web.rest** | HTTP contract, validation (`@Valid`), maps to/from DTOs. No business logic. |
| **service** | Business logic & transactions. Orchestrates persistence, AI, messaging, events. |
| **repository** | Spring Data JPA data access. |
| **domain** | Entities + enums; the persistent model. |
| **dto / mapper** | API-facing shapes; MapStruct converts entities → responses. |
| **messaging** | RabbitMQ producer/consumer (the async boundary). |
| **config** | Cross-cutting beans + typed `AppProperties` (`app.*`). |
| **exception** | Centralised error translation → `ApiError`. |

---

## 6. Data model

```mermaid
erDiagram
    ROOMS ||--o{ SENSOR_READINGS : "has"
    ROOMS ||--o{ TEMPERATURE_ANALYSES : "has"
    SENSOR_READINGS ||--|| TEMPERATURE_ANALYSES : "produces"

    ROOMS {
        bigint id PK
        string code UK "e.g. Room_A"
        string name
        int floor
        timestamptz created_at
    }
    SENSOR_READINGS {
        bigint id PK
        bigint room_id FK
        double temperature
        double humidity
        boolean motion
        string device_health
        timestamptz recorded_at
        timestamptz created_at
    }
    TEMPERATURE_ANALYSES {
        bigint id PK
        bigint room_id FK
        bigint reading_id FK
        double current_temp
        double predicted_temp
        string status
        string cause
        string diagnosis
        double confidence
        text report
        timestamptz created_at
    }
```

- **`rooms`** — registry of monitored rooms (auto-registered on first reading; a few are
  seeded by Flyway for demos).
- **`sensor_readings`** — immutable raw history; the context the AI uses.
- **`temperature_analyses`** — one AI report per reading (the "final report" table).

The schema is owned by **Flyway** (`src/main/resources/db/migration`). Hibernate runs in
`ddl-auto: validate` mode — it never alters the schema.

---

## 7. AI engine (the "brain")

A single interface decouples the pipeline from *how* intelligence is produced:

```java
public interface AiAnalysisService {
    AiResult analyze(SensorReading current, List<SensorReading> history);
}
```

Two implementations, selected by `app.ai.provider`:

- **`LocalStatisticalEngine`** — *default*, offline, deterministic. Predicts the next
  temperature with **least-squares linear regression** over recent history (blended with
  the latest value to dampen noise), classifies status against configurable thresholds,
  and derives a **rule-based cause/diagnosis** (rapid rise, rise+motion, high humidity,
  forecast crossing a threshold, device fault). Confidence scales with how much history
  exists and how well a line fits it (R²). No network, no key — the demo always works.
- **`OpenAiEngine`** — *optional* (`app.ai.provider=openai`). Sends room context to an
  OpenAI-compatible chat endpoint and parses a strict JSON reply. **Falls back to the
  local engine on any error** (missing key, network, bad JSON), so the LLM can never
  break the pipeline. It's marked `@Primary` and only created when enabled.

See [CONFIGURATION.md](CONFIGURATION.md#ai-engine) to switch engines.

---

## 8. Messaging & async processing

- A **topic exchange** routes `ReadingMessage(readingId)` to a **durable queue**, with a
  **dead-letter queue** for messages that fail processing.
- `ReadingProducer` publishes; `ReadingConsumer` (`@RabbitListener`) consumes on a worker
  thread and invokes `AnalysisService`.
- Messages carry only the **id** — the worker reads the authoritative row from the DB.
- This mirrors the original brief's "Laravel queue + worker" 1:1, and lets analysis scale
  independently of ingestion (add consumers / instances without touching the API).

---

## 9. Real-time dashboard

- `WebSocketConfig` enables **STOMP over WebSocket** (SockJS fallback) at `/ws`, with a
  simple broker on `/topic`.
- `DashboardSocketPublisher` broadcasts each new analysis to `/topic/rooms` and, for
  critical conditions, `/topic/alerts`.
- The Thymeleaf page (`templates/dashboard.html` + `static/js/dashboard.js`) loads an
  initial snapshot via REST, then subscribes over STOMP and updates the heat-map tiles,
  a live Chart.js trend, and a reports table — no polling.

---

## 10. Cross-cutting concerns

- **Validation** — Bean Validation on request DTOs; failures become a structured `ApiError`.
- **Error handling** — one `@RestControllerAdvice` (`GlobalExceptionHandler`) maps
  validation, not-found, and unexpected errors to consistent JSON.
- **Configuration** — all tunables under `app.*`, bound to the typed `AppProperties`
  record and overridable by environment variables. Profiles: `dev`, `test`, `prod`.
- **Observability** — Spring Boot **Actuator** (`/actuator/health`, `/metrics`,
  `/prometheus`) and **OpenAPI/Swagger UI** (`/swagger-ui.html`).
- **Async** — a dedicated `taskExecutor` runs `@Async` notifications off the pipeline.

---

## 11. Technology stack

| Concern | Choice |
|--------|--------|
| Language / runtime | Java 17 |
| Framework | Spring Boot 3.5 (Web, Data JPA, Validation, WebSocket, AMQP, Actuator) |
| Database | PostgreSQL + Flyway migrations |
| Messaging | RabbitMQ (Spring AMQP) |
| Mapping / boilerplate | MapStruct, Lombok |
| API docs | springdoc-openapi (Swagger UI) |
| Frontend | Thymeleaf + vanilla JS + Chart.js + SockJS/STOMP |
| Tests | JUnit 5, Spring Boot Test, **Testcontainers** (Postgres + RabbitMQ), Awaitility |
| Tooling | Docker Compose, Maven wrapper, Python sensor simulator |

---

## 12. Design decisions & rationale

| Decision | Why |
|----------|-----|
| **Pluggable AI, local default** | The demo must never depend on a paid API/network; the LLM is an optional upgrade with automatic fallback. |
| **WebSocket/STOMP over polling** | True real-time heat-map, less chatter, more professional. |
| **RabbitMQ queue + worker** | Decouples ingestion from analysis; genuinely scalable; mirrors the brief. |
| **After-commit events** | Avoids publishing/broadcasting data from a transaction that could roll back, and the Spring self-invocation transaction pitfall. |
| **DTO ↔ entity separation** | Stable API contract; entities never leak; avoids lazy-loading surprises. |
| **Flyway + `validate`** | Schema is versioned and code-reviewed; Hibernate never mutates it. |
| **Testcontainers** | Integration tests run against the *real* Postgres + RabbitMQ, not mocks. |

---

## 13. Scalability & future work

- Ingestion and analysis scale independently — run multiple app instances / consumers;
  RabbitMQ load-balances the queue.
- The dead-letter queue isolates poison messages for inspection.
- Planned: API-key auth on ingestion, FCM push notifications, device-onboarding/auth,
  raw-data retention/rollups, CI dashboards. See [../TODO.md](../TODO.md).
