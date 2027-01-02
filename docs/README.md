# Documentation index

This folder holds the documents of the project. Each document has one line below.
Name every new file in lowercase, with hyphens, in English. Put each meeting report in `meetings/` and name it with its date (`YYYY-MM-DD.md`).

## architecture/

How the product is built.

| Document | Content |
| --- | --- |
| [architecture/decisions/decisions.md](architecture/decisions/decisions.md) | Architecture decisions, with the alternatives and the consequences. |
| [architecture/decisions/system-overview.md](architecture/decisions/system-overview.md) | The parts of the system and how they connect. |
| [architecture/decisions/runtime-flows.md](architecture/decisions/runtime-flows.md) | What happens at run time, from the event to the Reaction. |
| [architecture/decisions/workflow-model.md](architecture/decisions/workflow-model.md) | The workflow model, the branches and the history. |
| [architecture/decisions/security.md](architecture/decisions/security.md) | Security and personal data. |
| [architecture/api/api-routes.md](architecture/api/api-routes.md) | The API routes. |
| [architecture/database/schema.md](architecture/database/schema.md) | The database schema. |
| [architecture/architecture-questions.md](architecture/architecture-questions.md) | The architecture question of each member. |

## technology-choices/

Why we chose each technology. These documents are a deliverable of the Plan milestone.

| Document | Content |
| --- | --- |
| [technology-choices/architecture-decision-matrix.md](technology-choices/architecture-decision-matrix.md) | Architecture: modular monolith with separate workers. |
| [technology-choices/database-decision-matrix.md](technology-choices/database-decision-matrix.md) | Database: one PostgreSQL primary. |
| [technology-choices/persistence-selection.md](technology-choices/persistence-selection.md) | Persistence options and the spike results. |
| [technology-choices/frontend-decision-matrix.md](technology-choices/frontend-decision-matrix.md) | Web client: React with Vite. |
| [technology-choices/mobile-application-selection.md](technology-choices/mobile-application-selection.md) | Mobile client selection. |
| [technology-choices/proxy-decision-matrix.md](technology-choices/proxy-decision-matrix.md) | Web server and reverse proxy: nginx and Traefik. |
| [technology-choices/spike-distance.md](technology-choices/spike-distance.md) | Distance travelled in each back-end spike. |

The spike code is in [`../poc/`](../poc/) and the spike notes are in [`../spikes/`](../spikes/).

## product/

What the product does.

| Document | Content |
| --- | --- |
| [product/product-scope.md](product/product-scope.md) | Product scope and real use. |
| [product/feature-selection.md](product/feature-selection.md) | Selection of the additional features. |
| [product/feature-criteria.md](product/feature-criteria.md) | Validation criteria of the selected features, with the proof of each one. |
| [product/demo-scenario.md](product/demo-scenario.md) | Scenario of the final demo, its preparation and what to do when a Service fails. |

## design/

User interface and graphic identity.

| Document | Content |
| --- | --- |
| [design/graphic-charter.md](design/graphic-charter.md) | Graphic charter of the web and mobile clients. |
| [design/graphic-charter.pdf](design/graphic-charter.pdf) | PDF version of the charter. |
| [design/graphic-charter-source.html](design/graphic-charter-source.html) | Source of the PDF. |
| [design/mockup-web-and-mobile.pdf](design/mockup-web-and-mobile.pdf) | Mockup of the web and mobile clients. |

The logo files are in [`../assets/logos/`](../assets/logos/).

## guides/

| Document | Content |
| --- | --- |
| [guides/how-to-run.md](guides/how-to-run.md) | How to run the persistence spikes. |

## presentations/

Slides of the defenses.

| Document | Content |
| --- | --- |
| [presentations/README.md](presentations/README.md) | List of the presentations and how to add one. |

## meetings/

One report for each meeting, named with the date of the meeting.
