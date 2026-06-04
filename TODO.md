# TODO — open decisions & future work

Best-practice defaults were chosen now so the system is fully working; these are
the points to revisit (raised during design — see the approved plan).

## ⛳ Needs credentials from the team (to unlock optional features)

These require a secret/account someone on the team must provide. Setup steps live in
[docs/CONFIGURATION.md](docs/CONFIGURATION.md).

- [ ] **🔑 OpenAI key → LLM mode** — provide an `OPENAI_API_KEY` and set
      `APP_AI_PROVIDER=openai` in `.env`. Already coded with automatic fallback to the
      local engine. *Owner: TBD.* → [setup](docs/CONFIGURATION.md#enable-openai-llm-mode)
- [ ] **🔥 Firebase service-account JSON → FCM push** — create a Firebase project, decide
      **web vs Android/iOS**, and share the service-account JSON. Server seam ready in
      `NotificationService`. *Owner: TBD.* → [plan](docs/CONFIGURATION.md#push-notifications-firebase-cloud-messaging--planned)

## Decisions deferred (with current default)
- [ ] **API security** — the ingestion + dashboard APIs are currently open (fine for the
      demo). Recommended next step: an API-key header on `POST /api/v1/readings` (and
      Spring Security for the dashboard). Decide whether graded scope needs it.
- [ ] **Device/hub registry & auth** — rooms auto-register on first reading. A formal
      device-onboarding/auth flow (per the "one hub, many detectors" brief) is future work.
- [ ] **Threshold tuning** — `app.thresholds.*` (warning 50°C, danger 65°C, rapid-rise 8°C)
      are sensible defaults; calibrate per real environment.
- [ ] **Raw-data retention / aggregation** — `sensor_readings` grows unbounded. Add a
      retention job or rollups for long-running deployments.

## Nice-to-have enhancements

- [ ] Per-room dedicated dashboard page with full report + diagnosis history.
- [ ] Prometheus/Grafana dashboards (Actuator `/actuator/prometheus` already exposed).
- [ ] Authentication for the Swagger UI in non-dev profiles.

## Done
- [x] CI workflow (GitHub Actions) running `./mvnw verify` with Testcontainers on every PR.
