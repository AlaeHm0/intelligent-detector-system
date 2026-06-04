# Intelligent Detector System (IDS)

> From data to intelligent decisions — real-time room monitoring, AI prediction, and diagnosis.

A full-stack **Spring Boot** platform that ingests room sensor readings, stores raw history,
runs AI analysis (predict the next temperature, classify status, diagnose the likely cause),
persists a report, alerts on critical conditions, and shows a **live dashboard** that updates
over WebSocket. Built for the SUPMTI group project; re-architected from the original
Python/Laravel/Blade brief onto a clean, layered, scalable Spring Boot stack.

## Architecture

```
Python simulator ──POST /api/v1/readings──▶ ReadingController
                                                │
                                          IngestionService ──save raw──▶ Postgres (sensor_readings)
                                                │ (after commit)
                                          ReadingProducer ──▶ [ RabbitMQ queue ] ──▶ ReadingConsumer (worker)
                                                                                          │
                                                                 AnalysisService ◀────────┘
                                                                   │ load history
                                                                   │ AiAnalysisService.analyze()  ← local engine (default) | OpenAI
                                                                   │ save report ──▶ Postgres (temperature_analyses)
                                                                   │ (after commit)
                                                   ┌───────────────┴───────────────┐
                                          DashboardSocketPublisher          NotificationService
                                          STOMP /topic/rooms                STOMP /topic/alerts (if DANGER)
                                                   │
                                          Thymeleaf dashboard (SockJS/STOMP + Chart.js) ── live heat-map
```

### Tech stack
Java 17 · Spring Boot 3.5 · Spring Web / Data JPA / Validation / WebSocket (STOMP) / AMQP ·
PostgreSQL + Flyway · RabbitMQ · MapStruct · Lombok · springdoc OpenAPI · Thymeleaf + Chart.js ·
JUnit 5 + Testcontainers · Docker Compose · Python sensor simulator.

### Packages (`ma.supmti.ids`)
| Package | Responsibility |
|---|---|
| `config` | `AppProperties`, RabbitMQ, WebSocket, OpenAPI configuration |
| `domain.entity` / `domain.enums` | JPA entities (`Room`, `SensorReading`, `TemperatureAnalysis`) and enums |
| `repository` | Spring Data JPA repositories |
| `dto` / `mapper` | API DTOs + MapStruct mappers (entities never leak out) |
| `service.ingestion` | Receive + persist readings, dispatch to queue after commit |
| `service.ai` | `AiAnalysisService` + `LocalStatisticalEngine` (default) + `OpenAiEngine` |
| `service.analysis` | Worker pipeline: history → AI → store → broadcast/alert |
| `service.room` / `service.notify` | Room registry + heat snapshot; critical alerts |
| `messaging` | RabbitMQ producer + consumer worker |
| `web.rest` / `web.view` / `web.ws` | REST API, Thymeleaf controller, STOMP publisher |
| `exception` | Global `@RestControllerAdvice` → `ApiError` |

## Documentation
- 📐 **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — full architecture: flow & logic
  (with diagrams), layered/technical view, data model, AI engine, design decisions.
- ⚙️ **[docs/CONFIGURATION.md](docs/CONFIGURATION.md)** — all env vars/profiles, how to
  enable OpenAI mode, and the planned FCM setup.
- 🤝 **[CONTRIBUTING.md](CONTRIBUTING.md)** — team workflow (branches, commits, PRs, review).
- ✅ **[TODO.md](TODO.md)** — open tasks to pick up.

## Prerequisites
- **Java 17** (`java -version`)
- **Docker** running (for Postgres + RabbitMQ, and for the Testcontainers tests)
- **Python 3.9+** (for the sensor simulator)
- **Git** — no Maven install needed; use the bundled wrapper `./mvnw`.

## Quick start

```bash
# 1) Start infrastructure (Postgres on host :5433, RabbitMQ on :5672, UI :15672)
docker compose up -d postgres rabbitmq

# 2) Run the app (dev profile, Flyway migrates the schema on boot)
./mvnw spring-boot:run

# 3) In another terminal, start the sensor simulator
cd simulator
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
python sensor_simulator.py
```

Then open:
- **Dashboard:** <http://localhost:8080/>
- **Swagger UI:** <http://localhost:8080/swagger-ui.html>
- **Health:** <http://localhost:8080/actuator/health>
- **RabbitMQ UI:** <http://localhost:15672> (user/pass `ids`/`ids`)

You should see the heat-map tiles update live, and a room flip to **WARNING/DANGER** when the
simulator injects a heat anomaly (with a red alert banner).

### Stopping
```bash
# Ctrl+C the app and the simulator, then:
docker compose down            # stop containers (keep data)
docker compose down -v         # stop and wipe the database volume
```

### Troubleshooting
- **`Port 5432 ... already in use` / DB connection refused** — a native Postgres may own
  `5432`; our Docker Postgres is on **`5433`** on purpose. Make sure containers are up:
  `docker ps` should show `ids-postgres` (healthy) and `ids-rabbitmq` (healthy).
- **App fails to start: cannot connect to RabbitMQ/DB** — run `docker compose up -d postgres rabbitmq`
  first and wait for both to be `healthy`.
- **Tests fail with Docker errors** — the Docker daemon must be running; Testcontainers
  needs it to start Postgres + RabbitMQ.
- **Dashboard shows rooms but no live updates** — confirm the app log shows
  `Worker received reading …`; if not, RabbitMQ isn't reachable.
- **Want LLM-generated analysis** — see [docs/CONFIGURATION.md](docs/CONFIGURATION.md#ai-engine)
  (default is the offline local engine; no key required).

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/readings` | Submit a sensor reading (`room_id`, `temperature`, `humidity`, `motion`, `device_health`) |
| `GET`  | `/api/v1/dashboard/rooms` | Heat-map snapshot (every room + latest analysis) |
| `GET`  | `/api/v1/analyses/latest?limit=20` | Latest analyses across rooms |
| `GET`  | `/api/v1/rooms/{code}/analyses?limit=30` | Recent analyses for one room |

Example:
```bash
curl -X POST http://localhost:8080/api/v1/readings \
  -H 'Content-Type: application/json' \
  -d '{"room_id":"Room_A","temperature":72,"humidity":60,"motion":true,"device_health":"OK"}'
```

## AI engine (pluggable)
- **Local (default):** `app.ai.provider=local`. Least-squares trend prediction + rule-based
  status/cause/diagnosis. No network, no key — the demo always works.
- **OpenAI:** `APP_AI_PROVIDER=openai` + `OPENAI_API_KEY=...`. Falls back to the local engine
  on any error, so it can never break the pipeline.

## Configuration
All settings live under `app.*` in `application.yml` and are overridable by environment
variables (see `.env.example`). Profiles: `dev` (default, docker infra), `test`
(Testcontainers), `prod` (env-driven).

## Tests
```bash
./mvnw test
```
Runs unit tests (prediction math), a web-slice test (validation/contract), and a full
end-to-end integration test that spins up **real Postgres + RabbitMQ** via Testcontainers and
asserts the ingest → queue → worker → AI → stored-report flow. Docker must be running.

## Contributing
See [CONTRIBUTING.md](CONTRIBUTING.md). Open items are tracked in [TODO.md](TODO.md).
