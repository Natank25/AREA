# Catalogue & Choice of Features (AREA)

## Feature Catalogue

| ID | Domain | Feature (topic) | Difficulty (1-3) |
| :--- | :--- | :--- | :---: |
| **AI-EVAL** | Artificial Intelligence | Model evaluation | 2 |
| **AI-GUARD** | Artificial Intelligence | Prompt injection defense | 2 |
| **AI-MULTIMODAL** | Artificial Intelligence | Multimodal inputs | 2 |
| **AI-NODE** | Artificial Intelligence | Autonomous AI node | 3 |
| **AI-PROMPT** | Artificial Intelligence | Prompt versioning | 1 |
| **AI-REVIEW** | Artificial Intelligence | Human validation | 2 |
| **ENG-ADMIN** | Software Engineering | Administration area | 2 |
| **ENG-ADR** | Software Engineering | Architecture decision records | 1 |
| **ENG-ASYNC** | Software Engineering | Asynchronous execution | 3 |
| **ENG-EXT** | Software Engineering | Extensible connectors | 2 |
| **ENG-RETRY** | Software Engineering | Retries and idempotency | 2 |
| **ENG-TEMPLATES** | Software Engineering | Shareable templates | 3 |
| **SEC-AUTH** | Security | Authentication hardening | 2 |
| **SEC-CRYPTO** | Security | Encryption at rest | 2 |
| **SEC-DEPS** | Security | Dependency scanning | 1 |
| **SEC-GDPR** | Security | Personal data compliance | 2 |
| **SEC-SSRF** | Security | SSRF protection | 2 |
| **SEC-THREAT** | Security | Threat modeling | 3 |
| **SYS-BACKUP** | Systems | Backup and restore | 2 |
| **SYS-HEALTH** | Systems | Health checks | 1 |
| **SYS-K8S** | Systems | Container orchestration | 3 |
| **SYS-OBS** | Systems | Observability | 3 |
| **SYS-RELEASE** | Systems | Release automation | 2 |
| **SYS-SECRETS** | Systems | Secrets management | 1 |

---

## Selected Features

Decision of the meeting of 2026-12-09. See [the meeting report](../meetings/2026-12-09.md).

| ID | Domain | Feature (topic) | Difficulty (1-3) | Owner |
| :--- | :--- | :--- | :---: | :--- |
| **AI-EVAL** | Artificial Intelligence | Model evaluation | 2 | Armand, Sacha |
| **AI-NODE** | Artificial Intelligence | Autonomous AI node | 3 | Armand, Sacha |
| **ENG-EXT** | Software Engineering | Extensible connectors | 2 | Armand, Natan |
| **ENG-TEMPLATES** | Software Engineering | Shareable templates | 3 | Quentin |
| **SEC-GDPR** | Security | Personal data compliance | 2 | Armand |
| **SYS-HEALTH** | Systems | Health checks | 1 | Quentin |
| **SYS-SECRETS** | Systems | Secrets management | 1 | Quentin |

AI-EVAL needs AI-NODE.

---

## Bonus Features

We do a bonus feature only when the selected features are complete. The list is in order of priority.

| ID | Domain | Feature (topic) | Difficulty (1-3) | Owner |
| :--- | :--- | :--- | :---: | :--- |
| **ENG-ADMIN** | Software Engineering | Administration area | 2 | Natan |
| **AI-PROMPT** | Artificial Intelligence | Prompt versioning | 1 | Sacha |
| **AI-REVIEW** | Artificial Intelligence | Human validation | 2 | Sacha |
| **SYS-BACKUP** | Systems | Backup and restore | 2 | Quentin |
| **SYS-K8S** | Systems | Container orchestration | 3 | Natan, Quentin |

---

## Removed Features

| ID | Reason |
| :--- | :--- |
| **AI-GUARD** | No member takes it. There is no time for it (meeting of 2026-12-09). |

---

## Total Difficulty

* **Selected difficulty:** **14** *(2 + 3 + 2 + 3 + 2 + 1 + 1)*
* **Minimum required difficulty:** **8** *(group of 4 members: $D \ge 2 \times M$)*
* **Selected difficulty with the bonus features:** **24** *(14 + 10 [2 + 1 + 2 + 2 + 3])*
