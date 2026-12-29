# Validation criteria of the selected features

Validator: Armand. Each owner writes the criteria and the proof for their own features.
A feature is delivered only when each criterion can be seen live.
The criteria are copied from the additional features document of the subject (`area-additional_features.pdf`).

For each criterion, the owner writes the proof: the command, the screen or the test that shows it.
SEC features also need the security evidence note.

## Selected features

### AI-NODE: Autonomous AI node

Owner: Armand, Sacha.

The AI service is in `ai/`. Its contract is `ai/openapi.yaml`. The Reactions `area.ai.classify` and `area.ai.summarize`
call it from the application server (pull request #189). A box is ticked only when the proof works on `dev`.

1. [ ] An AI node participates in the ordinary workflow and key path mechanism.
   - Proof: the Workflow "Triage with AI" runs a manual Action, then `area.ai.classify`, then a Condition on
     `{{ classify.category }}`. The text "urgent: the server is down" gives the notification "Urgent message".
     The text "lunch at noon" gives "Normal message". The Reactions are in `GET /api/v1/catalog` under the Service `area`.
   - Open: the Reactions are in pull request #189, not yet merged.
2. [ ] Model access sits behind an abstraction with a real implementation and a deterministic one, and switching between them is configuration.
   - Proof: `ai/app/providers.py` defines the abstract class `Provider` and the class `DeterministicProvider`.
     The variable `AI_PROVIDER` in `.env` selects the provider. The application server knows only the HTTP contract.
   - Open: the real implementation (Ollama) is not built.
3. [ ] Deterministic runs are reproducible with nothing leaving the machine. The evaluator runs the same workflow twice and compares.
   - Proof: with `AI_PROVIDER=deterministic`, the provider uses fixed rules and calls no network.
     In `ai/`, `pytest -k same_request` sends the same request twice and compares the two answers.
     The AI service has no published port in `docker-compose.yml`: only the containers of the stack can call it.
   - Open: the live proof (the same Workflow run twice, then the two Runs compared) needs pull request #189.
4. [ ] Cost is bounded by documented controls such as quota, timeout and size limits, each demonstrated with what the user sees when it is reached.
   - Proof: the input limit is 10 000 characters (`MAX_INPUT` in `ai/app/use_cases.py`, `maxLength` in the contract).
     A longer input gives the error `input_too_large` (422), and the Run step fails with no retry.
     In `ai/`, `pytest -k size_limit` checks that the code and the contract give the same limit.
   - Open: no quota and no timeout setting yet. The Run screen does not show the error yet.
5. [ ] Repeated identical work is served without a second outbound call.
   - Proof: none.
   - Open: no cache yet. The application server owns the cache (`ai/README.md`, "Rules").
6. [ ] A dry run exposes what would be requested without sending it.
   - Proof: `POST /v1/generate` with `"dryRun": true` gives the field `request` (what the provider would receive)
     and calls no provider. In `ai/`, `pytest -k dry_run` checks that the provider is not called and that the checks still run.
   - Open: the web client and the application server do not offer the dry run yet.
7. [ ] At least two use cases have declared input and output shapes and credible user stories.
   - Proof: `ai/openapi.yaml` declares `classify` (a text gives `category`, `urgent` or `normal`) and `summarize`
     (a text gives `summary`). User story: a support team sorts the incoming mail and gets a short summary
     of each urgent mail (`docs/product/demo-scenario.md`, pull request #194).
   - Open: tick the box when pull request #194 is merged.
8. [ ] Published keys are declared per instance, and a key path to an undeclared key is refused when the workflow is saved.
   - Proof: an AI block declares its keys in its parameter `outputs`. On save, a reference to `{{ classify.nothing }}`
     gives the error "Node X references classify.nothing, but classify does not publish nothing".
     The tests are in `WorkflowValidationTests` (`./gradlew test --tests '*WorkflowValidationTests'` in `backend/`).
   - Open: the check is in pull request #189, not yet merged.

### AI-EVAL: Model evaluation

Owner: Armand, Sacha. AI-EVAL requires AI-NODE; both count toward the selection.

1. [ ] A committed labelled set contains at least fifteen examples and documents how, and by whom, labels were produced.
   - Proof:
2. [ ] A reproducible command computes a metric appropriate to the evaluated use case, and the evaluator runs it.
   - Proof:
3. [ ] The measurement runs against the deterministic implementation as a stable control.
   - Proof:
4. [ ] At least two dated measurements make a change visible and identify the evaluated model.
   - Proof:
5. [ ] The documentation connects the client need, the implementation, the metric and its limitations, including weaknesses of the labelled set.
   - Proof:

### ENG-EXT: Extensible connectors
Owner: Armand, Natan.

### ENG-TEMPLATES: Shareable templates
Owner: Quentin.

### SEC-GDPR: Personal data compliance
Owner: Armand.

### SYS-HEALTH: Health checks
Owner: Quentin.

### SYS-SECRETS: Secrets management
Owner: Quentin.

## Bonus features

### AI-PROMPT: Prompt versioning

Owner: Sacha.

1. [ ] Every instruction sent to a model lives in a versioned artifact outside the source code, with a version identifier and a date.
   - Proof:
2. [ ] The version a node uses is configuration, and a rollback takes effect on the next run without touching the source code.
   - Proof:
3. [ ] One command runs two versions over a committed set of at least ten inputs and prints the same named measure for each, side by side.
   - Proof:
4. [ ] The command runs with no model available, on a deterministic implementation this requirement carries. Neither AI-NODE nor AI-EVAL is required, and a deterministic implementation shared with them counts once.
   - Proof:
5. [ ] At least two dated comparisons are committed with the version identifiers they compared.
   - Proof:

### AI-REVIEW: Human validation

Owner: Sacha.

1. [ ] A review node suspends the run, and nothing placed after it executes.
   - Proof:
2. [ ] A suspended run survives a restart of the application server.
   - Proof:
3. [ ] The web client lists pending reviews with the value produced before them, and an approval resumes the chain.
   - Proof:
4. [ ] A value edited before approval is what the following nodes receive through the ordinary key path mechanism.
   - Proof:
5. [ ] A rejected review ends the run as rejected, distinguishable from failed.
   - Proof:
6. [ ] An unanswered review reaches the configured terminal state after the configured delay, which the evaluator sets to one minute.
   - Proof:
7. [ ] The mobile client lists pending reviews, and acting on them is web only.
   - Proof:
8. [ ] The node makes no model call and is demonstrated on a chain producing a constant value. AI-NODE is not required.
   - Proof:
