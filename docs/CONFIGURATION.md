# Configuration & setup guide

All configuration lives under `app.*` in `src/main/resources/application.yml` and is
overridable by **environment variables**. Copy `.env.example` to `.env` for local
overrides — **`.env` is git-ignored; never commit secrets.**

## Profiles

| Profile | When | Datasource / broker |
|--------|------|----------------------|
| `dev` (default) | local development | docker-compose Postgres (`localhost:5433`) + RabbitMQ (`localhost:5672`) |
| `test` | automated tests | Testcontainers (random ports, wired automatically) |
| `prod` | deployment | everything from env vars (`SPRING_DATASOURCE_*`, `SPRING_RABBITMQ_*`) |

Select a profile with `SPRING_PROFILES_ACTIVE=prod ./mvnw spring-boot:run`.

## Environment variables

| Variable | Default | Meaning |
|----------|---------|---------|
| `SPRING_PROFILES_ACTIVE` | `dev` | Active profile |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `ids` | Compose Postgres credentials |
| `RABBITMQ_DEFAULT_USER` / `RABBITMQ_DEFAULT_PASS` | `ids` | Compose RabbitMQ credentials |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | — | DB connection (prod profile) |
| `SPRING_RABBITMQ_HOST` / `_PORT` / `_USERNAME` / `_PASSWORD` | — | Broker connection (prod profile) |
| `APP_AI_PROVIDER` | `local` | AI engine: `local` or `openai` |
| `OPENAI_API_KEY` | _(empty)_ | OpenAI key (only for `openai` mode) |
| `OPENAI_MODEL` | `gpt-4o-mini` | OpenAI model |

### Application tunables (`application.yml`)

```yaml
app:
  ai:
    provider: local        # local | openai
    history-size: 5         # past readings used as prediction context
  thresholds:
    warning-temp: 50.0      # >= this  -> WARNING
    danger-temp: 65.0       # >= this  -> DANGER
    rapid-rise-delta: 8.0   # rise vs previous reading counted as "rapid"
  messaging:
    exchange: ids.readings.exchange
    queue: ids.readings.queue
    routing-key: ids.reading.received
```

## Ports

| Service | Host port | Notes |
|---------|-----------|-------|
| App | `8080` | dashboard, API, Swagger, Actuator |
| PostgreSQL | `5433` | mapped to container `5432` (host `5432` is used by a native Postgres) |
| RabbitMQ AMQP | `5672` | |
| RabbitMQ UI | `15672` | login `ids` / `ids` |

---

## AI engine

The system runs the **local statistical engine by default** — no key, no internet.

### Enable OpenAI (LLM) mode

1. Get an API key from <https://platform.openai.com/>.
2. In `.env` (copied from `.env.example`):
   ```dotenv
   APP_AI_PROVIDER=openai
   OPENAI_API_KEY=sk-...your key...
   OPENAI_MODEL=gpt-4o-mini
   ```
3. Restart the app. `OpenAiEngine` becomes the active engine and **falls back to the
   local engine automatically** if the key is missing or a call fails — so this can
   never break a demo.

> Cost/network note: keep `local` for offline demos; switch to `openai` only when you
> want LLM-generated causes/diagnoses.

---

## Push notifications (Firebase Cloud Messaging) — planned

Critical (`DANGER`) alerts currently log and push to the dashboard via WebSocket
(`/topic/alerts`). FCM will add off-dashboard push. The integration point already exists
in `NotificationService.notifyIfCritical(...)` (marked with a `TODO`).

To wire it up we will need (from the team):

1. A **Firebase project** and its **service-account JSON** (Project settings → Service
   accounts → *Generate new private key*).
2. A decision on the **client**: **Web** (browser push) or **Android/iOS** app.

Planned server-side work:

- Add the `firebase-admin` dependency.
- Load the service-account JSON from a path/env var (e.g. `FIREBASE_CREDENTIALS`),
  **never committed** — add it to `.env`/secrets only.
- Add a `device_tokens` table + `POST /api/v1/devices` so clients register their FCM token.
- On `DANGER`, send a multicast push (title "🔥 Heat Alert", body with room + temperature).
- Gate it behind a config flag so it's inert until configured.

Tracked in [../TODO.md](../TODO.md).
