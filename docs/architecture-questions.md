# Architecture questions

Each member names at least one significant technical question. The question has real alternatives and no obvious answer.
The member investigates it and defends the decision at the end of the project.

## Armand

How do the hooks and the actions communicate with the services?

Source: open questions in `meetings-notes/Meeting-report-31-november.md`. Options and costs to write by Armand.

## Natan

How do we store hooks and actions in a modular way, so that users can create their own actions and reactions?

Source: open questions in `meetings-notes/Meeting-report-31-november.md`. Options and costs to write by Natan.

## Quentin

How and where do we save user data? Which types of data, and where: on the server, or in the cache of the app?

Source: open questions in `meetings-notes/Meeting-report-31-november.md`. Options and costs to write by Quentin.

## Sacha (web client)

How does the builder check, when the user saves, that every key path such as `{{ trigger.subject }}` (an example from the subject) points to a key that an earlier node declares?

The subject requires this check. It also asks for a catalogue that the clients do not hard-code.
Nothing is coded yet. This is an open question to investigate, not a decision.

| Option | Advantage | Cost |
| --- | --- | --- |
| The client reads the catalogue from the server and checks the keys | Fast feedback for the user | The rule exists twice |
| Only the server checks, on save | One rule | The user sees errors late |
| Both check, from one shared description of the rule | Fast feedback and one source | More work to build and keep in step |

The subject puts business rules on the server, so the server always has the final check.

To decide, build the check in the React spike with the catalogue endpoint (#9). Then compare the work needed,
the delay before the error message, and the risk that two rules disagree.
