# TODO — open decisions & future work

Best-practice defaults were chosen now so the system is fully working; these are
the points to revisit (raised during design — see the approved plan).

## Decisions deferred (with current default)

- [ ] **LLM provider** — default `app.ai.provider=local` (offline statistical engine, no key).
      To enable the LLM: set `APP_AI_PROVIDER=openai` + `OPENAI_API_KEY=...`. The
      `OpenAiEngine` already falls back to local on any error.
- [ ] **API security** — the ingestion + dashboard APIs are currently open (fine for the
      demo). Recommended next step: an API-key header on `POST /api/v1/readings` (and
      Spring Security for the dashboard). Decide whether graded scope needs it.
- [ ] **Push notifications (FCM)** — `NotificationService` logs + pushes a WebSocket alert
      today. Real mobile/web push (FCM) is stubbed; wire it if off-dashboard alerting is needed.
- [ ] **Device/hub registry & auth** — rooms auto-register on first reading. A formal
      device-onboarding/auth flow (per the "one hub, many detectors" brief) is future work.
- [ ] **Threshold tuning** — `app.thresholds.*` (warning 50°C, danger 65°C, rapid-rise 8°C)
      are sensible defaults; calibrate per real environment.
- [ ] **Raw-data retention / aggregation** — `sensor_readings` grows unbounded. Add a
      retention job or rollups for long-running deployments.

## Nice-to-have enhancements

- [ ] Per-room dedicated dashboard page with full report + diagnosis history.
- [ ] Prometheus/Grafana dashboards (Actuator `/actuator/prometheus` already exposed).
- [ ] CI workflow (GitHub Actions) running `./mvnw verify` with Testcontainers.
- [ ] Authentication for the Swagger UI in non-dev profiles.
