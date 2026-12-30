# Add an Action, a Reaction or a Condition

This guide explains how to add a capability to the server: an Action that starts a workflow, a Reaction that does
the work, or a Condition that chooses a branch. It shows one complete class of each kind, with its tests, and how to
check the result by hand.

All Java paths start at `backend/src/main/java/io/github/natank25/backend/`. Test paths start at
`backend/src/test/java/io/github/natank25/backend/`.

The examples use a service called `tasks`, a to-do list that users connect with OAuth. It is not part of the code:
it shows a complete service with a real HTTP call. The other examples, `area.equals` and `timer.daily`, are not in the
code either. Copy them to try the guide. The classes that do exist are named in each section.

## Contents

1. [Concepts](#1-concepts)
2. [Add a service](#2-add-a-service)
3. [Add a Reaction](#3-add-a-reaction)
4. [Add a Condition](#4-add-a-condition)
5. [Add an Action](#5-add-an-action)
6. [Use an OAuth connection in a runner](#6-use-an-oauth-connection-in-a-runner)
7. [Errors](#7-errors)
8. [Tests](#8-tests)
9. [Check by hand](#9-check-by-hand)
10. [Troubleshooting](#10-troubleshooting)
11. [Checklist](#11-checklist)

## 1. Concepts

### Node kinds

A workflow is a tree of nodes. Each node has a kind:

| Kind | In the API | Interface | What it does |
| --- | --- | --- | --- |
| Action | `action` | `TriggerCapability` | Starts the workflow. A workflow has exactly one. |
| Condition | `condition` | `ConditionRunner` | Chooses the true or the false branch. It changes nothing. |
| Reaction | `reaction` | `ReactionRunner` | Does the work, such as sending a message. |

In the code and the database, an Action is called a trigger (`NodeKind.TRIGGER`, `TriggerCapability`).

### One capability is one class

Each capability is one Spring bean (`@Component`) in `connectors/<service>/`. There is no list to update: the server
finds the beans when it starts.

- The **catalog** (`catalog/CatalogDefinitionRegistry`) reads the beans and serves them at `GET /api/v1/catalog`.
  The clients build their editor from it. Do not write the list of services in a client.
- The **engine** (`execution/RunnerRegistry`) finds the runner of each node by its `type_key` and runs it, in the
  worker process.

### The `type_key`

Every capability has a key of the form `service.capability`, such as `timer.every` or `area.notify`.

- It matches `^[a-z][a-z0-9_]*\.[a-z0-9_.]+$`: lowercase letters, digits and `_`.
- The part before the first dot is the key of a `ConnectorService`.
- It is stored in each saved node. **Do not rename it** once it is merged: the saved workflows would no longer find
  their runner.

`typeKey()` returns it, and `definition().key()` must return the same value.

### The definition

`definition()` returns a `CapabilityDefinition`. The catalog shows it to the clients, and the server checks a
workflow against it when it is saved.

| Field | Meaning |
| --- | --- |
| `key` | The `type_key`. |
| `name`, `description` | Text shown to the user. |
| `parameters` | The fields of the node's `config`. Use `ParameterDefinition.required(...)` or `.optional(...)`. |
| `outputs` | The fields of the output that later nodes can read. Use `new OutputDefinition(...)`. |
| `dynamicOutputs` | `true` when the output may hold other fields than `outputs`. Default `false`. |
| `tags` | Words for search and filters. Default empty. |
| `category`, `type` | Leave them out. The catalog sets them from the service and the kind. |

Pick the constructor that has the fields you need:

```java
new CapabilityDefinition(key, name, description, parameters, outputs);
new CapabilityDefinition(key, name, description, parameters, outputs, tags);
new CapabilityDefinition(key, name, description, parameters, outputs, dynamicOutputs);
new CapabilityDefinition(key, name, description, parameters, outputs, dynamicOutputs, tags);
```

When a workflow is saved, the server checks each node's `config`:

- each required parameter is present, and a required text is not blank;
- there is no parameter that the definition does not declare;
- a value of type `string` is a text, and a value of type `boolean` is `true`, `false` or one reference.
  Other types are not checked yet.

### References

A node reads the output of an earlier node with `{{ nodeKey.field }}`, for example
`{"title": "New mail from {{ start.from }}"}`. The rules are in
[workflow-model.md](../architecture/decisions/workflow-model.md#data-between-steps). In short:

- The engine replaces the references **before** it calls your runner. Your code receives plain values.
- A text that is only one reference takes the value with its JSON type. A reference inside a longer text becomes text.
- A reference to a missing or `null` value fails the step, without a retry.
- When a workflow is saved, the server checks that the node key runs earlier, and that this node publishes the field.
  A reference to a field that the node does not publish is refused. So declare every output: the clients also use
  the declaration to offer the right fields.

A type can let each node choose the fields it publishes: add an optional `outputs` parameter (see `PublishedKeys`).
The node lists its fields, separated by commas, and each one must be in the `outputs` of the type.
Example: the AI Reactions (`connectors/area/ai/`). A type with `dynamicOutputs`, such as the manual start, publishes any field.

### What a runner receives

`run()` and `evaluate()` receive a `StepContext`:

| Field | Meaning |
| --- | --- |
| `executionId` | The run that the step belongs to. |
| `ownerId` | The user who owns the workflow. Use it to read their data and their connections. |
| `nodeKey` | The key of the node being run. |
| `config` | The node's config, with every reference already replaced. Never `null`. |

## 2. Add a service

A service groups capabilities, such as `timer`, `area` or `google`. Skip this section if your capability belongs to
a service that exists.

1. Make the folder `connectors/<service>/`.
2. Add a class that implements `ConnectorService`, with `@Component`. `key()` is the first part of the `type_key` of
   its capabilities, and it matches `^[a-z][a-z0-9_]*$`.
3. If users connect an account with OAuth 2.0, return an `OAuthDefinition` from `oauth()`. See below.

You do not need a database migration. When the API starts, `catalog/CatalogServiceSync` adds a row in
`catalog.services` for each service that has none. The row holds only what can change at run time: whether an
administrator disabled the service.

A service without OAuth, such as `connectors/timer/TimerService.java`:

```java
@Component
public class TimerService implements ConnectorService {

    public static final String KEY = "timer";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "Timer";
    }

    @Override
    public String description() {
        return "Starts workflows on a schedule.";
    }
}
```

### A service with OAuth

`oauth()` gives the facts that are the same for every deployment: the authorization address, the token address,
the scopes, and the extra parameters of the authorization request. The client ID and the secret are configuration.

`connectors/tasks/TasksService.java`:

```java
package io.github.natank25.backend.connectors.tasks;

import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.OAuthDefinition;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The {@code tasks} service of the catalog: a to-do list that users connect with OAuth. */
@Component
public class TasksService implements ConnectorService {

    public static final String KEY = "tasks";

    /** Address of the service's REST API. */
    public static final String API_URL = "https://api.tasks.example.com";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "Tasks";
    }

    @Override
    public String description() {
        return "Create tasks in a to-do list.";
    }

    @Override
    public Optional<OAuthDefinition> oauth() {
        return Optional.of(new OAuthDefinition(
                "https://tasks.example.com/oauth/authorize",
                "https://tasks.example.com/oauth/token",
                List.of("tasks.write"),
                Map.of()));
    }
}
```

`OAuthDefinition` refuses, when the server starts:

- an address that is not HTTPS;
- an empty list of scopes, or a blank scope;
- a blank extra parameter, or one that the server sets itself (`response_type`, `client_id`, `redirect_uri`,
  `scope`, `state`, `code_challenge`, `code_challenge_method`).

Ask for the scopes of all the capabilities of the service. A user who connected before you added a scope must
connect again. `connectors/google/GoogleService.java` adds `access_type=offline`, which Google needs to give a
refresh token.

Then give the credentials to **both** the API and the worker, because the worker uses and refreshes the tokens:

- In a properties file: `area.connections.oauth.tasks.client-id` and `area.connections.oauth.tasks.client-secret`.
- As environment variables: `AREA_CONNECTIONS_OAUTH_TASKS_CLIENT_ID` and `AREA_CONNECTIONS_OAUTH_TASKS_CLIENT_SECRET`.
- With Docker Compose: add these two variables to `server-api` and `server-worker` in `docker-compose.yml`, as for
  Google, and add `TASKS_CLIENT_ID=` and `TASKS_CLIENT_SECRET=` to `.env.example`.

Register `<area.public-url>/api/v1/connections/tasks/callback` with the provider. A service without credentials is
listed, but users cannot connect it. The other settings (`area.public-url`, the encryption key) are explained in
[backend/README.md](../../backend/README.md).

## 3. Add a Reaction

A Reaction implements `ReactionRunner`:

- `run(StepContext)` does the work and returns its output: a map with the fields declared in `outputs`.
- `idempotent()` tells if running it twice with the same input has the same effect as running it once.
  It is `false` by default.

The class below creates a task with the owner's account. It is the complete example: it reads its config, gets the
OAuth token, calls the service and maps each failure to the right `StepException`.

`connectors/tasks/CreateTaskReaction.java`:

```java
package io.github.natank25.backend.connectors.tasks;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Creates a task for the owner of the workflow. Example: {@code {"title": "Reply to {{ start.from }}"}}. */
@Component
public class CreateTaskReaction implements ReactionRunner {

    public static final String TYPE_KEY = "tasks.create_task";

    private final ConnectionTokens tokens;
    private final RestClient http;

    public CreateTaskReaction(ConnectionTokens tokens, RestClient.Builder http) {
        this.tokens = tokens;
        // The builder bean is shared: clone it before changing it.
        this.http = http.clone().baseUrl(TasksService.API_URL).build();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Create a task",
                "Creates a task in the owner's to-do list.",
                List.of(
                        ParameterDefinition.required("title", "Title", "string", "Title of the task."),
                        ParameterDefinition.optional("notes", "Notes", "string", "Text added to the task.")),
                List.of(
                        new OutputDefinition("taskId", "Task", "string", "Identifier of the new task."),
                        new OutputDefinition("url", "Address", "string", "Web address of the new task.")),
                List.of("tasks", "productivity"));
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        if (!(context.config().get("title") instanceof String title) || title.isBlank()) {
            throw StepException.permanent("tasks.create_task needs a 'title'");
        }
        Map<String, Object> request = new HashMap<>();
        request.put("title", title.strip());
        if (context.config().get("notes") instanceof String notes && !notes.isBlank()) {
            request.put("notes", notes);
        }

        // Asked at each step, never kept: it may have been refreshed since the last run.
        String token = tokens.accessToken(context.ownerId(), TasksService.KEY);
        CreatedTask task;
        try {
            task = http.post()
                    .uri("/tasks")
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(CreatedTask.class);
        } catch (HttpClientErrorException e) {
            // A 4xx will fail again, except "too many requests". The message never holds the token.
            if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                throw StepException.retryable("Tasks is rate limiting the requests", e);
            }
            throw StepException.permanent(
                    "Tasks refused the task: " + e.getStatusCode().value());
        } catch (RestClientException e) {
            // A 5xx, a timeout or a network error: a later try can succeed.
            throw StepException.retryable("Tasks is not reachable", e);
        }
        if (task == null || task.id() == null) {
            throw StepException.permanent("Tasks returned no task");
        }
        return Map.of("taskId", task.id(), "url", task.url());
    }

    /** The fields of the service's answer that the reaction reads. */
    record CreatedTask(String id, String url) {}
}
```

Points to keep:

- **Check the config yourself.** The server checks it on save, but a reference can bring an empty or unexpected
  value at run time. A missing value is a permanent failure.
- **Return exactly the declared outputs.** A later node reads them with `{{ task.taskId }}`.
- **Keep `idempotent()` to `false`** here: creating the task twice gives two tasks. Return `true` only when a second
  run has no extra effect, as `connectors/area/NotifyReaction.java` does (it finds the notification it already
  created for the same execution and node).
- **The call can be stopped.** A step that reaches the workflow's step timeout (30 seconds by default) is interrupted.
  Give the HTTP client a timeout shorter than that.

A simpler Reaction without OAuth or HTTP: `connectors/area/NotifyReaction.java`.

### When a Reaction is run again

| Case | What the engine does |
| --- | --- |
| `run()` returns | The step succeeds. Its output is stored. |
| `StepException.permanent(...)` | The execution fails. |
| `StepException.retryable(...)` | The job runs again later, up to the workflow's `max_attempts` (3 by default). |
| The step timeout is reached, or the worker stops during the call | Run again only if `idempotent()` is `true`. Otherwise the execution fails, because the first call may have worked. |

## 4. Add a Condition

A Condition implements `ConditionRunner`. `evaluate(StepContext)` returns `true` or `false`, and the engine follows
the matching branch.

- **It must not change anything** outside the server: no message, no write. The engine runs it again after a timeout.
- **Leave its `outputs` empty.** The catalog adds the `result` output (a boolean) to every Condition, and the engine
  stores it.

`connectors/area/EqualsCondition.java`:

```java
package io.github.natank25.backend.connectors.area;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import org.springframework.stereotype.Component;

/** True when two texts are equal. Example: {@code {"value": "{{ start.status }}", "expected": "done"}}. */
@Component
public class EqualsCondition implements ConditionRunner {

    public static final String TYPE_KEY = "area.equals";

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Text equals",
                "Selects the true branch when a text equals another text, and the false branch otherwise.",
                List.of(
                        ParameterDefinition.required("value", "Text", "string", "Text to compare."),
                        ParameterDefinition.required("expected", "Expected text", "string", "Text it must equal.")),
                List.of(),
                List.of("text", "comparison"));
    }

    @Override
    public boolean evaluate(StepContext context) throws StepException {
        Object value = context.config().get("value");
        Object expected = context.config().get("expected");
        if (value == null || expected == null) {
            throw StepException.permanent("area.equals needs 'value' and 'expected'");
        }
        return value.toString().equals(expected.toString());
    }
}
```

Example in the code: `connectors/area/ContainsCondition.java`.

## 5. Add an Action

An Action starts a workflow. Its output is the data of the event that started the run, and the first Reaction reads
it with `{{ <action node key>.<field> }}`.

How an Action fires depends on its kind:

| Kind | Interface | Status |
| --- | --- | --- |
| Scheduled | `ScheduledTrigger` | Supported. Follow [Scheduled Action](#scheduled-action). |
| Manual | `TriggerCapability` | Only `area.manual`. See [Manual Action](#manual-action). |
| Event, by polling | `PolledTrigger` | Supported. Follow [Polled Action](#polled-action). |
| Event, by webhook | none yet | **Not supported yet.** See [Webhook Action](#webhook-action). |

When a user enables a workflow (`POST /workflows/{id}/enable`), `api/workflow/WorkflowActivationService` creates the
subscription of its Action. It accepts `area.manual`, the `ScheduledTrigger` beans and the `PolledTrigger` beans.
Any other Action is refused with `its action is not available yet`.

### Scheduled Action

A scheduled Action implements `ScheduledTrigger`:

- `validate(config)` returns one message per invalid field, or an empty list. The server calls it when a workflow is
  saved and when it is enabled, so a bad config is refused early.
- `nextRun(config, previous, now)` returns the first run strictly after `now`. `previous` is the run that was planned
  last. Return empty when the config is invalid or when the Action will not fire again: the schedule then stops.

The worker (`hooks/TimerTriggers`) fires the due Actions about once a second. A run missed while no worker was up is
skipped, not run late. The output of every scheduled Action is `scheduledAt` and `firedAt`, so declare those two.

`connectors/timer/DailyTrigger.java`:

```java
package io.github.natank25.backend.connectors.timer;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ScheduledTrigger;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Fires every day at a local time: {@code {"time": "08:00", "zone": "Europe/Paris"}}. */
@Component
public class DailyTrigger implements ScheduledTrigger {

    public static final String TYPE_KEY = "timer.daily";

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Every day",
                "Starts the workflow every day at the configured time.",
                List.of(
                        ParameterDefinition.required("time", "Time", "string", "Local time, such as 08:00."),
                        ParameterDefinition.optional(
                                "zone", "Time zone", "string", "Time zone, such as Europe/Paris; defaults to UTC.")),
                // The worker gives every scheduled trigger these two outputs.
                List.of(
                        new OutputDefinition(
                                "scheduledAt",
                                "Scheduled at",
                                "string",
                                "When the run was planned, as an ISO-8601 instant."),
                        new OutputDefinition(
                                "firedAt", "Fired at", "string", "When the run started, as an ISO-8601 instant.")),
                List.of("time", "schedule"));
    }

    @Override
    public List<String> validate(Map<String, Object> config) {
        List<String> errors = new ArrayList<>();
        Object time = config.get("time");
        if (time == null) {
            errors.add("time is required");
        } else {
            try {
                LocalTime.parse(time.toString());
            } catch (DateTimeException e) {
                errors.add("time must be a time such as 08:00");
            }
        }
        Object zone = config.get("zone");
        if (zone != null) {
            try {
                ZoneId.of(zone.toString());
            } catch (DateTimeException e) {
                errors.add("zone must be a time zone such as Europe/Paris");
            }
        }
        return errors;
    }

    @Override
    public Optional<Instant> nextRun(Map<String, Object> config, Instant previous, Instant now) {
        if (!validate(config).isEmpty()) {
            return Optional.empty();
        }
        LocalTime time = LocalTime.parse(config.get("time").toString());
        ZoneId zone = ZoneId.of(config.getOrDefault("zone", "UTC").toString());
        ZonedDateTime next = now.atZone(zone).with(time);
        if (!next.toInstant().isAfter(now)) {
            next = next.plusDays(1).with(time);
        }
        return Optional.of(next.toInstant());
    }
}
```

`nextRun()` must not throw. A config saved before you changed `validate()` can still be in the database: return empty
for it. Example in the code: `connectors/timer/EveryTrigger.java`.

### Manual Action

`area.manual` (`connectors/area/ManualAction.java`) starts a workflow when its owner calls
`POST /workflows/{id}/run`. The JSON object posted with the request becomes the Action's output, so its fields are
chosen by the caller: the definition sets `dynamicOutputs` to `true` and declares no output.

The firing is done by `hooks/ManualTrigger`, and `WorkflowActivationService` recognizes only the key `area.manual`.
A second manual Action needs a change there: talk to the team first.

### Polled Action

A polled Action asks an external service for its new events, such as "a new mail arrived". It implements
`PolledTrigger`:

- `validate(config)`, as for a scheduled Action.
- `interval(config)` returns the time between two polls. It is 5 minutes by default, and never less than
  `PolledTrigger.MINIMUM_INTERVAL` (1 minute): a shorter interval is raised to it. Mind the rate limits of the service.
- `poll(PollRequest)` returns a `PollResult`: the new events, oldest first, and the new **state**.

The state is the position of the Action in the service, such as the time or the id of the last event seen. The
worker stores it in `hooks.subscriptions.state` and gives it to the next poll in `request.state()`. Keep it small, and
put only JSON values in it (texts, numbers, booleans).

Rules that the worker (`hooks/PolledTriggers`) applies:

- **The first poll only sets the position.** When the workflow is enabled, the state is empty. The events of the
  first poll start no run: the mail received before the workflow was enabled must not start it. With an empty state,
  you can return the current position without calling the service, as the example below does.
- **The returned state must not be empty.** An empty state is not stored: the next poll gets the previous one again.
- **An event starts one run.** Each `PolledEvent` has the event's own id at the service, such as the id of the mail.
  The database refuses the same id twice for a workflow (decision D9). So a poll may return events that an earlier poll
  returned: ask for a little more than needed when the service's times are not precise (Notion rounds `created_time`
  to the minute, for example).
- **The payload is the Action's output.** Give it exactly the declared `outputs`.
- **A failed poll is tried again at the next interval.** Throw `StepException`, as a runner does. The state is kept,
  and the other workflows are still polled. A failure is not shown to the user yet, only in the worker logs.
- **`poll()` must not change anything** in the service, and must not start anything itself.
- When an administrator disables the owner or a service of the workflow, the worker does not call the service, and
  it empties the state: once enabled again, the workflow starts from a new position.
- The events and the new state are stored together. If the workflow is disabled or enabled again during a poll, its
  result is dropped.

`connectors/tasks/NewTaskTrigger.java` starts a workflow for each new task of the owner:

```java
package io.github.natank25.backend.connectors.tasks;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.PollRequest;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledEvent;
import io.github.natank25.backend.connectors.PolledTrigger;
import io.github.natank25.backend.connectors.StepException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Starts the workflow for each new task of the owner. Example: {@code {"list": "Home"}}. */
@Component
public class NewTaskTrigger implements PolledTrigger {

    public static final String TYPE_KEY = "tasks.new_task";

    private final ConnectionTokens tokens;
    private final RestClient http;

    public NewTaskTrigger(ConnectionTokens tokens, RestClient.Builder http) {
        this.tokens = tokens;
        this.http = http.clone().baseUrl(TasksService.API_URL).build();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "New task",
                "Starts the workflow when a task is added to the owner's to-do list.",
                List.of(ParameterDefinition.optional(
                        "list", "List", "string", "Name of the list to watch; every list when empty.")),
                List.of(
                        new OutputDefinition("taskId", "Task", "string", "Identifier of the task."),
                        new OutputDefinition("title", "Title", "string", "Title of the task."),
                        new OutputDefinition("url", "Address", "string", "Web address of the task.")),
                List.of("tasks", "productivity"));
    }

    @Override
    public List<String> validate(Map<String, Object> config) {
        Object list = config.get("list");
        if (list != null && !(list instanceof String text && !text.isBlank())) {
            return List.of("list must be a text");
        }
        return List.of();
    }

    @Override
    public PollResult poll(PollRequest request) throws StepException {
        // First poll: start from now, without calling the service.
        if (!(request.state().get("since") instanceof String since)) {
            return new PollResult(List.of(), Map.of("since", Instant.now().toString()));
        }
        String token = tokens.accessToken(request.ownerId(), TasksService.KEY);
        TaskPage page;
        try {
            page = http.get()
                    .uri(uri -> uri.path("/tasks")
                            .queryParam("created_after", since)
                            .queryParamIfPresent("list", Optional.ofNullable(request.config().get("list")))
                            .queryParam("order", "asc")
                            .build())
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .body(TaskPage.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                throw StepException.retryable("Tasks is rate limiting the requests", e);
            }
            throw StepException.permanent("Tasks refused the request: " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw StepException.retryable("Tasks is not reachable", e);
        }
        List<Task> tasks = page == null || page.tasks() == null
                ? List.of()
                : page.tasks().stream().filter(task -> task.id() != null).toList();
        List<PolledEvent> events = tasks.stream()
                .map(task -> new PolledEvent(
                        task.id(),
                        Map.of(
                                "taskId", task.id(),
                                "title", Objects.toString(task.title(), ""),
                                "url", Objects.toString(task.url(), ""))))
                .toList();
        // "created_after" includes the time itself: the last task comes back at the next poll, and is dropped then.
        String next = tasks.isEmpty() ? since : tasks.getLast().createdAt();
        return new PollResult(events, Map.of("since", next == null ? since : next));
    }

    /** The fields of the service's answer that the Action reads. */
    record TaskPage(List<Task> tasks) {}

    record Task(String id, String title, String url, String createdAt) {}
}
```

The worker polls about once a second for the due workflows, in its own loop: a slow service does not delay the
scheduled Actions. When the owner has not connected the service, or must connect it again, `accessToken()` throws a
permanent `ConnectionUnavailableException` at each poll, without calling the service. Polling starts again by itself
once the owner connects the service.

### Webhook Action

An Action that the service calls on a public address of AREA (a webhook) **cannot be added yet**. `hooks/Subscription`
has a `webhookSecretHash` for it, but there is no route and no interface. The route, and how it checks the sender, must
be agreed with the team first.

## 6. Use an OAuth connection in a runner

A runner acts with the account that the workflow's owner connected. Inject `connections/ConnectionTokens` and ask for
a token at each step, as `CreateTaskReaction` does above:

```java
String token = tokens.accessToken(context.ownerId(), TasksService.KEY);
```

- The token is valid for at least 60 more seconds. When it was about to expire, `ConnectionTokens` refreshed it
  first, and stored the new one.
- **Do not keep the token** in a field or a cache. Ask again at the next step.
- **Never put the token** in an output, a log or an error message. Outputs and errors are stored and shown to the user.
- When no valid token can be given, `accessToken()` throws `ConnectionUnavailableException`. It is a
  `StepException`, so let it go up:
  - permanent when the user has not connected the service, or must connect it again (the provider refused the refresh
    token);
  - retryable when the provider is unreachable, overloaded (429) or failing (5xx).
- If the service answers 401 to your own call, the token was refused: fail with a permanent `StepException`.

The user connects the service with `GET /connections/{service}/authorize`. See
[backend/README.md](../../backend/README.md) for the full flow.

## 7. Errors

### In a runner

Throw a `StepException` when a step fails:

| Use | When | Effect |
| --- | --- | --- |
| `StepException.permanent(message)` | Trying again gives the same result: a missing value, a 4xx answer, a refused token. | The execution fails. |
| `StepException.retryable(message, cause)` | A later try can succeed: a 5xx answer, a 429, a timeout, a network error. | The job runs again later. |

Write a message that helps the user fix the problem, such as `tasks.create_task needs a 'title'`. It is stored in the
execution history. Do not throw other exceptions: catch the exceptions of your HTTP client and convert them.

`Unknown reaction type <key>` (or `Unknown condition type <key>`) is a permanent failure from
`execution/RunnerRegistry`: a saved node names a `type_key` that no bean has. It happens when a capability was removed
or renamed after a workflow used it, or when the worker runs an older build than the API.

### When the server starts

The server does not start when the catalog is not valid. `CatalogDefinitionRegistry` stops it with one of these
messages:

| Message | Cause |
| --- | --- |
| `The reaction type notify of ... is not of the form service.capability` | The `type_key` has no dot, or has capital letters or other characters. |
| `The reaction type slack.send names unknown service slack` | No `ConnectorService` has the key before the dot. |
| `The definition of reaction type area.notify has another key` | `definition().key()` is not `typeKey()`, or `definition()` returns `null`. |
| `The reaction type area.notify is declared twice` | Two beans of the same kind use the same `type_key`. |

The kind in the message is `action`, `reaction` or `condition`. Other startup errors:

- `catalog.services` refuses a service key that does not match `^[a-z][a-z0-9_]*$`.
- `OAuthDefinition` refuses an invalid definition (see [A service with OAuth](#a-service-with-oauth)).
- `area.connections.oauth.<service> does not match a service that uses OAuth`: the configuration has credentials for
  a service whose `oauth()` is empty.

## 8. Tests

Add a test class next to each new class, in the same package under `backend/src/test/java/`. Test the success, each
missing or invalid config value, and each failure. Check that a failure is retryable or not.

A runner is a plain class, so test it without Spring: build it with `new` and give it a `StepContext`.

`connectors/area/EqualsConditionTests.java`:

```java
package io.github.natank25.backend.connectors.area;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EqualsConditionTests {

    private final EqualsCondition condition = new EqualsCondition();

    @Test
    void comparesTheTexts() throws StepException {
        assertThat(condition.evaluate(context(Map.of("value", "done", "expected", "done"))))
                .isTrue();
        assertThat(condition.evaluate(context(Map.of("value", "open", "expected", "done"))))
                .isFalse();
    }

    @Test
    void missingFieldsFailWithoutRetry() {
        assertThatThrownBy(() -> condition.evaluate(context(Map.of("value", "done"))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "check", config);
    }
}
```

For a runner that calls a service, mock `ConnectionTokens` and answer the HTTP calls with `MockRestServiceServer`.
Bind it to the builder **before** you build the runner.

`connectors/tasks/CreateTaskReactionTests.java`:

```java
package io.github.natank25.backend.connectors.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CreateTaskReactionTests {

    private static final UUID OWNER = UUID.randomUUID();

    private final ConnectionTokens tokens = mock(ConnectionTokens.class);
    private final RestClient.Builder builder = RestClient.builder();
    // Bound before the reaction is built, so the reaction's client sends its requests here.
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final CreateTaskReaction reaction = new CreateTaskReaction(tokens, builder);

    @Test
    void createsTheTaskWithTheOwnersToken() throws Exception {
        when(tokens.accessToken(OWNER, "tasks")).thenReturn("owner-token");
        server.expect(requestTo(TasksService.API_URL + "/tasks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer owner-token"))
                .andRespond(withSuccess(
                        "{\"id\": \"42\", \"url\": \"https://tasks.example.com/42\"}", MediaType.APPLICATION_JSON));

        Map<String, Object> output = reaction.run(context(Map.of("title", "Pay the rent")));

        assertThat(output).containsEntry("taskId", "42").containsEntry("url", "https://tasks.example.com/42");
        server.verify();
    }

    @Test
    void missingTitleFailsWithoutRetry() {
        assertThatThrownBy(() -> reaction.run(context(Map.of())))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    @Test
    void aServerErrorIsRetried() throws Exception {
        when(tokens.accessToken(OWNER, "tasks")).thenReturn("owner-token");
        server.expect(requestTo(TasksService.API_URL + "/tasks")).andRespond(withServerError());

        assertThatThrownBy(() -> reaction.run(context(Map.of("title", "Pay the rent"))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void aRefusedRequestIsNotRetriedAndHidesTheToken() throws Exception {
        when(tokens.accessToken(OWNER, "tasks")).thenReturn("owner-token");
        server.expect(requestTo(TasksService.API_URL + "/tasks")).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> reaction.run(context(Map.of("title", "Pay the rent"))))
                .isInstanceOf(StepException.class)
                .hasMessageNotContaining("owner-token")
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), OWNER, "task", config);
    }
}
```

For a scheduled Action, test `validate()` with a valid and each invalid config, and `nextRun()` with fixed instants.
`DailyTriggerTests` for the example above:

```java
package io.github.natank25.backend.connectors.timer;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DailyTriggerTests {

    private final DailyTrigger trigger = new DailyTrigger();

    @Test
    void firesLaterTheSameDayOrTheNextDay() {
        Map<String, Object> config = Map.of("time", "08:00", "zone", "Europe/Paris");
        Instant beforeEight = Instant.parse("2026-12-22T06:00:00Z"); // 07:00 in Paris
        Instant afterEight = Instant.parse("2026-12-22T08:00:00Z"); // 09:00 in Paris

        assertThat(trigger.nextRun(config, beforeEight, beforeEight)).contains(Instant.parse("2026-12-22T07:00:00Z"));
        assertThat(trigger.nextRun(config, afterEight, afterEight)).contains(Instant.parse("2026-12-23T07:00:00Z"));
    }

    @Test
    void listsEachInvalidField() {
        assertThat(trigger.validate(Map.of("time", "08:00"))).isEmpty();
        assertThat(trigger.validate(Map.of())).containsExactly("time is required");
        assertThat(trigger.validate(Map.of("time", "8h", "zone", "Mars/Olympus")))
                .containsExactly("time must be a time such as 08:00", "zone must be a time zone such as Europe/Paris");
    }

    @Test
    void anInvalidConfigHasNoNextRun() {
        Instant now = Instant.now();
        assertThat(trigger.nextRun(Map.of("time", "8h"), now, now)).isEmpty();
    }
}
```

For a polled Action, test the first poll, a poll with new events, the state it returns, and each failure, with
`MockRestServiceServer` as above. `NewTaskTriggerTests` for the example above:

```java
package io.github.natank25.backend.connectors.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.PollRequest;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledEvent;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class NewTaskTriggerTests {

    private static final UUID OWNER = UUID.randomUUID();
    private static final Map<String, Object> STATE = Map.of("since", "2026-12-24T08:00:00Z");

    private final ConnectionTokens tokens = mock(ConnectionTokens.class);
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final NewTaskTrigger trigger = new NewTaskTrigger(tokens, builder);

    @Test
    void theFirstPollSetsThePositionWithoutCallingTheService() throws StepException {
        PollResult result = trigger.poll(new PollRequest(OWNER, Map.of(), Map.of()));

        assertThat(result.events()).isEmpty();
        assertThat(result.state()).containsKey("since");
        server.verify();
    }

    @Test
    void returnsTheNewTasksAndMovesThePosition() throws Exception {
        when(tokens.accessToken(OWNER, "tasks")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(TasksService.API_URL + "/tasks")))
                .andExpect(queryParam("created_after", "2026-12-24T08:00:00Z"))
                .andExpect(header("Authorization", "Bearer owner-token"))
                .andRespond(withSuccess(
                        """
                        {"tasks": [
                          {"id": "7", "title": "Pay the rent", "url": "https://tasks.example.com/7",
                           "createdAt": "2026-12-24T09:00:00Z"}
                        ]}
                        """,
                        MediaType.APPLICATION_JSON));

        PollResult result = trigger.poll(new PollRequest(OWNER, Map.of(), STATE));

        assertThat(result.events())
                .containsExactly(new PolledEvent(
                        "7", Map.of("taskId", "7", "title", "Pay the rent", "url", "https://tasks.example.com/7")));
        assertThat(result.state()).isEqualTo(Map.of("since", "2026-12-24T09:00:00Z"));
        server.verify();
    }

    @Test
    void aServerErrorIsRetryable() throws Exception {
        when(tokens.accessToken(OWNER, "tasks")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(TasksService.API_URL + "/tasks")))
                .andRespond(withServerError());

        assertThatThrownBy(() -> trigger.poll(new PollRequest(OWNER, Map.of(), STATE)))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void listMustBeAText() {
        assertThat(trigger.validate(Map.of("list", "Home"))).isEmpty();
        assertThat(trigger.validate(Map.of("list", 3))).containsExactly("list must be a text");
    }
}
```

More examples: `connectors/area/NotifyReactionTests.java`, `connectors/area/ContainsConditionTests.java`.

Tests that already exist check the whole catalog. They fail if your class breaks a rule:

| Test | What it checks |
| --- | --- |
| `catalog/CatalogDefinitionRegistryTests` | The startup errors of [Errors](#when-the-server-starts). |
| `ApiRuntimeIntegrationTests` | Each capability of the catalog has a runner, and each service has a `catalog.services` row. |
| `architecture/ArchitectureTests` | `workflow/` and `execution/` do not import a class of `connectors/<service>/`, and no feature package imports `api/` or `worker/`. |

The last rule means that the engine knows a capability only through the interfaces of `connectors/`. A runner may use
the services of other packages, such as `connections/ConnectionTokens` or `notification/NotificationService`.

When you add a **service**, update `ApiRuntimeIntegrationTests.catalogListsConfirmedServicesAndTheirCapabilities`:
it checks the number of services in the catalog and their order (sorted by key). Also add your service to
`testsupport/Catalogs.productionBeans()` if a unit test needs the full catalog.

Run the checks from `backend/` before you open a pull request:

```sh
./gradlew spotlessApply
./gradlew check
```

The tests need Docker: they start a PostgreSQL container.

## 9. Check by hand

Start the stack from the repository root. See [README.md](../../README.md) for the settings.

```sh
cp .env.example .env
docker compose up --build
```

The commands below use `curl` and `jq`, and the proxy at `http://127.0.0.1:8082`. They build the workflow "manual
start, then a notification", which needs no external account. Replace the Reaction with yours, and change its
`config`.

1. Check that the capability is in the catalog:

   ```sh
   API=http://127.0.0.1:8082/api/v1
   curl -s $API/catalog | jq '.services[] | {key, actions: [.actions[].key], reactions: [.reactions[].key]}'
   curl -s $API/catalog | jq '.conditions[].key'
   ```

2. Create an account and sign in:

   ```sh
   curl -s -X POST $API/auth/register -H 'Content-Type: application/json' \
     -d '{"username": "guide_check", "password": "guide-check-password"}'
   TOKEN=$(curl -s -X POST $API/auth/login -H 'Content-Type: application/json' \
     -d '{"username": "guide_check", "password": "guide-check-password"}' | jq -r .accessToken)
   ```

3. Validate the workflow without saving it. The answer is `valid` and the list of `errors`:

   ```sh
   NODES='[
     {"key": "start", "kind": "action", "typeKey": "area.manual", "config": {}, "nextNodeKey": "notify"},
     {"key": "notify", "kind": "reaction", "typeKey": "area.notify",
      "config": {"title": "Guide check", "body": "{{ start.message }}"}}
   ]'
   curl -s -X POST $API/workflows/validate -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d "{\"nodes\": $NODES}"
   ```

4. Save it, enable it and run it. The posted object is the output of `start`:

   ```sh
   WORKFLOW=$(curl -s -X POST $API/workflows -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d "{\"name\": \"Guide check\", \"nodes\": $NODES}" | jq -r .id)
   curl -s -X POST $API/workflows/$WORKFLOW/enable -H "Authorization: Bearer $TOKEN"
   EXECUTION=$(curl -s -X POST $API/workflows/$WORKFLOW/run -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -d '{"message": "It works"}' | jq -r .executionId)
   ```

5. Read the result. The worker runs the execution within a few seconds:

   ```sh
   curl -s $API/executions/$EXECUTION -H "Authorization: Bearer $TOKEN" | jq
   curl -s $API/notifications -H "Authorization: Bearer $TOKEN" | jq
   ```

   The execution shows each step with its status, its output and its error. Run it again if it is still queued.

For a scheduled Action, enable the workflow and wait for the time you configured, then list the runs with
`GET /workflows/$WORKFLOW/executions`. For a polled Action, enable the workflow, create an event in the service after
the first poll (it comes within a few seconds and only sets the position), and wait one interval. For an OAuth service, connect your account first with
`GET /connections/<service>/authorize`, then read `GET /connections`. Swagger UI, at `http://127.0.0.1:8082/api/docs`, shows every route.

## 10. Troubleshooting

| Symptom | Cause | Fix |
| --- | --- | --- |
| The server does not start, with a message about a `type` | The `type_key` or the definition breaks a catalog rule. | See [When the server starts](#when-the-server-starts). |
| The capability is not in `GET /catalog` | The class has no `@Component`, or is outside the `io.github.natank25.backend` package. | Add `@Component`, and put the class in `connectors/<service>/`. |
| The whole service is not in `GET /catalog` | An administrator disabled it. | Check `GET /admin/services`, then `PATCH /admin/services/{key}`. |
| Saving the workflow fails: `uses unknown reaction type` | The node's `kind` does not match the class, or the API runs an older build. | Use the kind of the interface. Rebuild with `docker compose up --build`. |
| Saving fails: `unknown parameter`, `is required` or `must be a string` | The `config` does not match `parameters`. | Fix the `config`, or the definition. |
| Saving fails: `references x, which is not a node that runs before it` | A reference names a node that is not before this one. | Read only nodes on the path from the Action. |
| Enabling fails: `its action is not available yet` | The Action is neither `area.manual`, a `ScheduledTrigger` nor a `PolledTrigger`. | Implement one of them. See [Add an Action](#5-add-an-action). |
| The execution fails: `Unknown reaction type` | The worker has no bean for the key. | Rebuild the worker. See [In a runner](#in-a-runner). |
| The execution fails: a missing reference | A reference reads a field that the earlier node did not return. | Return every declared output, or fix the reference. |
| The execution fails: the service is not connected | The owner has not connected the OAuth service, or must connect it again. | Connect it with `GET /connections/<service>/authorize`. |
| A Reaction ran twice | It is `idempotent()` and timed out, or it threw a retryable failure after doing the work. | Throw a retryable failure only before the work, and keep `idempotent()` `false` unless a second run has no effect. |
| The polled Action starts no run | The first poll only sets the position, the poll fails, or the events have ids already seen. | Wait two intervals. Look for `Could not poll subscription` in the worker logs. Give each event its own id. |
| The scheduled Action never fires again | `nextRun()` returned empty, or the worker is not running. | Look for `Schedule of workflow ... stopped` in the worker logs. Check `docker compose ps`. |

## 11. Checklist

- [ ] The class is in `connectors/<service>/`, has `@Component`, and implements one runner interface.
- [ ] The `type_key` is `service.capability`, and `definition().key()` returns it.
- [ ] The definition has a name and a description, each parameter, and each output.
- [ ] The runner checks its config and throws `StepException`, permanent or retryable.
- [ ] A Reaction is `idempotent()` only when a second run has no effect.
- [ ] A Condition changes nothing and declares no output.
- [ ] A polled Action returns a non-empty state, the service's own event ids, and changes nothing in the service.
- [ ] A runner that uses OAuth asks `ConnectionTokens` at each step and never shows the token.
- [ ] A new OAuth service has its credentials in the configuration of the API and the worker.
- [ ] A test class covers the success, the invalid config and each failure.
- [ ] A new service is counted in `ApiRuntimeIntegrationTests.catalogListsConfirmedServicesAndTheirCapabilities`.
- [ ] `./gradlew spotlessApply` and `./gradlew check` pass.
- [ ] The workflow works by hand ([Check by hand](#9-check-by-hand)).

A new node kind, such as a loop, is not a capability: it changes the database, the workflow validation, the engine
and the clients. Talk to the team first, and write the decision in `docs/architecture/decisions/`.
