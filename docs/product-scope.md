# Product scope and real use

## Purpose

AREA lets a person connect the tools they use every day, so that one event starts a chain of tasks without any effort.
The user builds the chain once on the web client. The server then runs it alone, even when no client is open.

## Users and needs

| User | Need | What AREA gives |
| --- | --- | --- |
| A student or a developer in a small team | Stop copying information by hand between mail, GitHub and chat | A workflow that moves the information and warns the team |
| A person with many mails | Know what is urgent without reading all mails | A daily digest and an alert for urgent mails |
| Any team member | Send a regular report without writing it again each time | A button that sends the report and a notification |

## Three real workflows

Each workflow saves real time. We do not chain services only because we can.

1. **Daily mail digest.**
   - Trigger: scheduled, every day at 08:00 (the time is a setting).
   - Steps: fetch the mails of yesterday, then a condition (more than N unread mails?).
   - Yes branch: summarize the mails with the AI node, then send a notification with the summary.
   - No branch: end. Value: the user reads one short summary instead of opening the mailbox.
2. **Urgent mail to a GitHub issue.**
   - Trigger: a mail is received.
   - Condition: the subject contains "urgent".
   - Yes branch (four reactions): create a GitHub issue, send a notification to the team, send an acknowledgment mail
     to the sender, add a calendar event for the follow-up.
   - No branch: send the acknowledgment mail only.
   - Value: no urgent mail is lost, and the team sees the issue at once. This workflow is the demo with four reaction nodes.
3. **One click status report.**
   - Trigger: manual, a button on the web client with an optional text field.
   - Steps: send the report mail to the group, then send a notification.
   - Value: the weekly report takes one click.

## Services, actions and reactions

An item marked **(idea)** is not confirmed yet. The team chose the other items at the meeting of 2026-12-01.

| Service | Needs OAuth 2.0 | Actions (events) | Reactions (tasks) |
| --- | --- | --- | --- |
| Timer | No | Scheduled time reached | |
| AREA (our internal service) | No | Manual trigger (button) | Send notification |
| Google (Gmail and Calendar) | Yes | Mail received; event about to start (idea) | Send mail; create event (idea) |
| GitHub | Yes | New issue (idea) | Create issue (idea) |
| Discord | Yes | | Send direct message (idea) |

Count against the subject (4 members):

| Rule | Required | With the ideas | Chosen today |
| --- | --- | --- | --- |
| Services (S) | at least 5 | 5 | 3 (Timer, AREA, Google) |
| Services with OAuth 2.0 | at least half of S | 3 of 5 (Google, GitHub, Discord) | 1 of 3 (Google) |
| Actions plus reactions (A + R) | at least 10 | 10 (5 actions, 5 reactions) | 5 (3 actions, 2 reactions) |

With the ideas, the counts reach the minimum with no margin. The team must confirm the ideas or replace them.

## What the user can do

- Create an account, confirm it, sign in with a password or with an identity provider (OpenID Connect).
- Subscribe to services, and give access to the ones that use OAuth 2.0.
- Build a workflow on the web client: one trigger, one or more reactions, and at most one condition.
- Turn a workflow on or off, and see what it did, on the web client and on the mobile client.

## Out of scope

- Building a workflow on the mobile client. The mobile client lists, turns on, turns off and shows the history.
- Nested conditions, and branches that merge again.
- Running user code. A workflow only replaces data between nodes.

## How we know it works

- The three workflows above run from end to end in the live demo.
- The demo shows the workflow with four reaction nodes.
- The data model does not limit a workflow to four reactions.
