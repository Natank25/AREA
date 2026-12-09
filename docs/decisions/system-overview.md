# 02. System overview

## Goal

AREA connects services through workflows. An event (the **trigger**) starts a
sequence of reactions, optionally controlled by a condition. The server runs the
sequence without requiring a client to stay open.

The project includes a server, a web client for building workflows and a mobile
client for viewing and controlling them.

## Current decisions and requirements

| Area | Known state |
|---|---|
| Server architecture | To be decided. Actual state: One modular monolith/image with `api`, `hook-worker` and `executor` processes |
| Database | One PostgreSQL primary, module schemas and roles |
| Server | Language and framework are confirmed and detailed in `decisions.md`|
| Web | React, TypeScript, Vite and React Flow, recorded in its selection matrix |
| Mobile | Kotlin, Android is required. Informations in `decisions.md`|
| API | OpenAPI description and service catalogue required by the brief |
| Build | Docker Compose required; container layout is open |

Sources and details for these statuses are in
[01-decisions.md](decisions.md). This documentation does not
claim that all these components have been implemented.

## Logical view

```text
Web client ──┐
             ├── API process ───────── PostgreSQL
Mobile client┘
Hook worker ──┬─────────────────────── PostgreSQL
              └─────────────────────── External services
Executor ─────┬─────────────────────── PostgreSQL
              └─────────────────────── External services
```

This diagram shows the process split recorded in the architecture matrix, not a
completed deployment. API-to-worker communication, queue technology and worker
scaling remain undecided.

## Product responsibilities

- **Server**: business rules, accounts, service connections, catalogue, workflow
  validation and execution, persistence and API.
- **Web**: registration and main user journey, service configuration, workflow
  creation and management.
- **Mobile**: workflow overview, enable/disable and history. Workflow creation is
  web-only.
- **Hook worker**: asynchronous detection of external or scheduled events.
- **Executor**: runs workflow reactions after an event is accepted.

The brief requires the mobile app to allow configuration of the server network
address, at least two languages, and WCAG AA accessibility for both clients. These
are delivery criteria, not evidence that they have already been met.
