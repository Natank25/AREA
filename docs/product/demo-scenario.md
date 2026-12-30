# Scenario of the final demo

This document describes the Workflow that the team shows at the final defense, how to prepare it, and what to do
when a Service fails. It replaces the second workflow of [product-scope.md](product-scope.md), which used GitHub:
nobody works on the GitHub Service yet.

## Need

A person receives many mails. Some are urgent and get lost among the others. The person reads every mail to find
them, then copies the urgent ones into a to-do list and answers the sender.

The Workflow does this work alone, with no client open. The person reads one short note for each urgent mail.

## The Workflow "Urgent mail triage"

```text
Action    google.mail_received           a mail arrives in the Gmail inbox
Reaction  area.ai.classify               {{ action.body }}  ->  category: urgent or normal
Reaction  area.ai.summarize              {{ action.body }}  ->  summary
Condition area.contains                  {{ classify.category }} contains "urgent"
  true    Reaction  area.notify          "Urgent: {{ action.subject }}", body {{ summarize.summary }}
          Reaction  notion.create_page   page in the "Urgent" database, with the summary
          Reaction  google.send_mail     answer to the sender: "Your mail is received, we treat it today."
  false   Reaction  notion.create_page   page in the "Read later" database, with the summary
```

The true branch runs five Reactions: `area.ai.classify`, `area.ai.summarize`, `area.notify`, `notion.create_page` and
`google.send_mail`. The subject asks for at least four.

| Service | OAuth 2.0 | Blocks in the Workflow |
| --- | --- | --- |
| Google (Gmail) | yes | `google.mail_received`, `google.send_mail` |
| Notion | yes | `notion.create_page` |
| AREA | no | `area.ai.classify`, `area.ai.summarize`, `area.contains`, `area.notify` |

## What the demo shows

1. A real event of an external Service starts the Workflow: no click, no client open.
2. Two Services with OAuth 2.0 act for the user: Gmail and Notion.
3. The AI blocks publish declared keys, and a later block reads them with `{{ classify.category }}`.
4. One Condition with two branches.
5. The Run history shows each step, its input and its output.

## Status of the blocks

| Block | Status | Ticket |
| --- | --- | --- |
| `google.mail_received`, `google.send_mail` | in review | #192 |
| `area.ai.classify`, `area.ai.summarize` | in review | #189 |
| `area.contains`, `area.notify` | done | |
| `notion.create_page` | to do | #79 |

Two changes are necessary for this scenario:

1. `google.mail_received` must publish the address of the sender. Without it, `google.send_mail` cannot answer.
2. The Gmail Action polls every 5 minutes. For the demo, the interval must be a setting of the node, with the
   minimum of 1 minute.

## Prepare the demo

Do these steps the day before the defense:

1. Start the stack from a fresh clone, with the [README](../../README.md).
2. Make a demo account, then connect Google and Notion from the Services page.
3. In Notion, make the two databases "Urgent" and "Read later", and share them with the connection.
4. Build the Workflow in the builder, save it and enable it.
5. Send one urgent mail and one normal mail from a second mail account. Check the two Runs.
6. Record the screen during step 5: the mail, the Run history, the notification, the Notion page and the answer.
7. Put the recording on the demo machine. Do not depend on the network to play it.

## Run the demo

1. Show the Workflow in the builder and explain each block in one sentence.
2. From a phone, send the urgent mail to the demo inbox.
3. While the poll waits, show the Run of the day before and the declared keys of the AI blocks.
4. Show the new Run: each step, the category, the summary.
5. Show the result: the notification in the web client, the Run in the mobile client, the Notion page, and the
   answer in the inbox of the sender.

## When a Service fails

| Problem | Action |
| --- | --- |
| Google or Notion does not answer | Play the recording from step 6. Show the failed step in the Run history: the error is retryable. |
| The poll is late | Show the Run of the day before, then come back to the new Run at the end. |
| No model is available for the AI | Nothing to do: the deterministic provider gives the same answer each time, with no network. |
| The network of the room fails | Play the recording. The stack runs on the local machine. |
