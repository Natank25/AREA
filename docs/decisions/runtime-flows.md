# 03. Runtime flows

## From trigger to execution

```text
An occurrence is detected or received by a trigger
        ↓
AREA identifies and records the occurrence
        ↓
The corresponding workflow is scheduled for execution
        ↓
A worker runs the reactions and evaluates any condition
        ↓
The result is persisted and available to the clients
```

Scheduled events, manual events and events from an external service are the
triggers recorded for the initial scope. The API request or client must
not need to stay open during execution.

## Required guarantees

- Repeated delivery of an occurrence must not keep creating new executions.
- A failure or restart must not silently lose work that AREA has accepted.
- External-service errors must be visible in the history and must not prevent
  unrelated workflows from running.
- Retry behaviour and any risk of repeating a side-effecting reaction must be
  documented.
- Calls to external services must have bounded timeouts.

These guarantees follow from the brief and the selected worker architecture.
Issue #92 implements them as follows (D9, D14):

- The occurrence is inserted with `ON CONFLICT (subscription_id, external_event_id)
  DO NOTHING`. The execution and its job are created in the same transaction, only
  when the occurrence is new. A scheduled trigger uses its scheduled time as the
  event id.
- A disabled workflow, or one using a service disabled by an admin, starts no
  execution.
- The execution keeps the workflow version that was current when it was created.
- The worker claims jobs with `SKIP LOCKED` and a lease, retries retryable failures
  with a backoff up to an attempt limit, and records every step, the condition
  result included. See D14.
- Each step runs with the step timeout of the workflow settings. A failing step
  fails its execution only.

## Initial triggers on record

| Trigger | Example occurrence |
|---|---|
| Manual | The user starts the workflow from AREA |
| Scheduled | The trigger's configured time is reached |
| Mail received | A new mail matches the configured parameters |

Actual detection of external events depends on the selected services and their
APIs. Webhooks are not a general project decision, their use must be decided per
integration.

## Initial reactions on record

- Send an AREA notification.
- Send a mail.

GitHub, Discord and Calendar are ideas in the product documents, not integrations
confirmed at this date.

## Do not confuse this design with the current code

Previously proposed detailed designs (`hook_event` and `execution` tables and
idempotency keys) are technical options, not confirmed decisions or
implementations. `SKIP LOCKED`, leases and exponential retries are implemented by
#92 (D14).
