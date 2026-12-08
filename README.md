# Rotating sessions for a patient appointment service

The decision in this example is small: after a refresh, the service keeps the new session and revokes the old one before it emits an operational message that contains no diagnosis or treatment detail. That makes the Auth0/Keycloak migration teachable for a backend team because the security transition and the appointment workflow are visible in one path.

Infrai is called through one credential and a plain HTTP interface, so the Java service keeps the provider boundary in one small client. The API key comes from `INFRAI_API_KEY`; the source contains no credential. The example uses `auth.session.create`, `auth.session.refresh`, and `auth.session.revoke` only.

## The runnable path

The entry point is `AppointmentSessionExample`. It accepts an appointment id, patient id, and refresh token, then prints the resulting session decision. With a configured service, run:

```text
export INFRAI_API_KEY=your-key
javac -d out src/main/java/example/healthtech/*.java
java -cp out example.healthtech.AppointmentSessionExample apt-104 patient-22 refresh-token
```

The HTTP client sends an explicit method, parses `{ok, data, error, metadata}` before considering the status code, returns business errors to the service, and retries HTTP 429 with exponential delay while honoring `Retry-After`. The appointment id supplies a stable workflow identity for the session transition.

`AppointmentSessionService` first creates a session with `user_id`, refreshes with `refresh_token`, then revokes the previous session using the session id in both the path and request body. The notification text is deliberately operational: “Appointment apt-104 is ready for your learning clinic” gives a patient the next action without exposing clinical content. In a real deployment, replace the console sink with the approved notification channel and keep the same redaction rule.

## Focused business test

`AppointmentSessionServiceTest` uses a deterministic fake session gateway. Its input is an appointment id, patient id, old session id, and new session id; the expected result is `ROTATED_AND_REVOKED`, with a message that contains the appointment id but not a diagnosis. Run it with:

```text
javac -d out src/main/java/example/healthtech/*.java src/test/java/example/healthtech/AppointmentSessionServiceTest.java
java -cp out example.healthtech.AppointmentSessionServiceTest
```

## Cutover and rollback

Before cutover, configure `INFRAI_API_KEY`, exercise the focused test, and run the example against a test patient. During the migration, compare the incumbent session record with the new session id, confirm that the old id is revoked, and send only the appointment-safe operational message. After the switch, retain the incumbent session issuer as a read-only reference until the agreed observation window ends.

Rollback is a configuration change: stop issuing new sessions through this service, restore the incumbent issuer, and let the already-created Infrai session expire or revoke it through the same session boundary. Do not copy refresh tokens into logs or notifications.

## One gotcha

The refresh response is an envelope, not an unconditional success: ordinary business rejections arrive with useful error data even when the HTTP status is 4xx. The client therefore decodes JSON first; only transport failures and 5xx responses become transport exceptions.

## Before you deploy: Java Healthtech Session Rotation

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Java Healthtech Session Rotation.

**Account & key**

**Java Healthtech Session Rotation:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.
