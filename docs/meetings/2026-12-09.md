**CR réunion du 09/12** (soir)

**Avancement**
- Armand : routes API, runtime flows, sécurité, vue d'ensemble du système et modèle de workflow (branches, historique) documentés. Il ouvre la PR `docs/decisions`, puis code les routes API une fois la base de Natan finie.
- Natan : Docker Compose du backend fait, Spring Boot connecté à la base. La base est la priorité du MVP : sans elle, pas d'Actions ni de Reactions.
- Quentin : travaille sur la connexion au serveur et sa mise en place pour le mobile. Sacha relit sa branche pour comprendre.
- Sacha : charte graphique mergée (#75), squelette du client web en cours.

**Services (figés)**
- Google, Discord, Notion (Sacha), GitHub, Deezer (Armand).
- Timer : une Action, pas un service. Plus de question sur sa Reaction.
- Mots du sujet partout : Action, Reaction, Workflow, Condition, Service, Run.

**Features additionnelles**
- Gardées : AI-NODE, AI-EVAL, ENG-TEMPLATES, ENG-EXT (Armand avec Natan), SEC-GDPR (Armand vérifie l'implémentation), SYS-HEALTH, SYS-SECRETS.
- Bonus, dans l'ordre : ENG-ADMIN en premier, puis AI-PROMPT, AI-REVIEW, SYS-BACKUP, SYS-K8S.
- Retirée : AI-GUARD (personne ne la prend, pas le temps).

**Décisions**
- Règles du workflow : Natan écrit la doc. Notifications : centre dans l'app. Spring Boot génère l'OpenAPI.
- `docs/` rangé par Sacha après la PR d'Armand. Client web : `web/`, Sacha, simple d'abord, l'objectif est la CI. Mobile : dossier `mobile/`.
- Catalogue : tout le monde, surtout Armand et Natan. Doc du catalogue une fois les services décidés. Historique : Sacha (front).

**À faire**
- Tous : un ticket par technologie choisie et par service.
- Sacha : user flows. Natan : #53 (OIDC). Quentin : doc mobile Kotlin et sa question d'archi.

**Défense du MVP : mardi 15/12 à 14h. Dépôt figé la veille : 14/12 à 23h42. Ce qui est poussé après ne compte pas.**
