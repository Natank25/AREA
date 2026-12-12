# 04. Workflow model

## Required structure

A workflow represents an **AREA**, the smallest automated sequence:

- A trigger represents the Action that starts the sequence.
- One or more reactions represent the REActions.
- A condition is optional and can direct execution to one of two branches.
- There is at most one condition, with no nesting.
- Branches terminate and do not merge.
- A workflow without a condition or with a single reaction remains valid.
- The model does not impose a limit of four reactions, although the demonstration
  must include at least four.

The server validates the structure when the user saves the workflow. Whether the
builder uses a canvas or a form is a client choice; the builder is web-only.

## Empty branches: D8, adopted decision

An empty branch is one that a condition can select but that has no following
reaction. This question concerns workflow structure and behaviour, not a Git
branch.

**Decision:** an empty branch is valid and ends successfully. For example, do
nothing if a mail subject does not contain "urgent". This avoids adding a no-op
reaction solely to end the branch.

Both condition successors may be empty; the condition result is still recorded in
the execution history. For all other nodes, no successor means the path ends. See
[D8](decisions.md#d8-empty-workflow-branches).

## Data between steps

The brief requires nodes to declare the values they can produce. A later step may
use values from earlier steps through references such as `{{ trigger.subject }}`.
The server must reject a reference to an undeclared value when the workflow is
saved.

Substitution passes data; it must never evaluate user-supplied code. The rules
implemented by the execution engine (#92):

- A reference is `{{ nodeKey.field.subfield }}`, with optional spaces inside the
  braces. `nodeKey` is the key of an earlier node; a list item is reached by its
  index, such as `{{ trigger.labels.0 }}`.
- The trigger's output is the occurrence payload. A condition's output is
  `{"result": true|false}`. A reaction's output is what its runner returns.
- A string that is a single reference takes the value with its JSON type. A
  reference inside a longer text is converted to text; objects and arrays become
  JSON.
- A reference with no value, or a `null` value, fails the step with an error naming
  the reference. The step is not retried.
- Text brought in by a value is never scanned again for references.

## History and versions

Changes to a workflow must not silently alter an execution already in progress.
The brief requires viewable history but does not prescribe a versioning
mechanism. Immutable versions, a definition snapshot at start, or another
mechanism are open choices to document before implementation.
