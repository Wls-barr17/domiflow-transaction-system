# Wompi Sandbox — local setup

The DomiFlow sign-in form only asks for email and password. Never copy Wompi keys into React, the browser or the login form.

Sandbox keys live in `backend/.env`, which Spring Boot loads at startup. Fill these variables with the test values from the Wompi merchant dashboard:

```properties
WOMPI_ENVIRONMENT=sandbox
WOMPI_PUBLIC_KEY=pub_test_...
WOMPI_INTEGRITY_SECRET=test_integrity_...
WOMPI_EVENTS_SECRET=test_events_...
```

Restart Spring Boot after saving. `backend/.env` is ignored by Git. Do not paste real keys into this file: it only documents variable names, and Spring does not read credentials from it.

## Webhooks

To test webhooks locally, configure a public HTTPS URL ending in `/api/webhooks/wompi` in the Wompi Sandbox environment and tunnel it to port 8080 of the backend.

The backend verifies every event's SHA-256 checksum with `WOMPI_EVENTS_SECRET` (constant-time comparison), checks that amount and currency match the stored attempt, and processes repeated deliveries idempotently, so Wompi retries are safe.
