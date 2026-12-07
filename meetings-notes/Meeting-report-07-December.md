**CR réunion du 07/12** (2h, KB4, tous présents, Armand à distance)

**Avancement**
- Armand : doc d'archi recommencée de zéro sur `docs/decisions`. Architecture globale documentée, une partie poussée.
  Blocage : informations éparpillées, pas centralisées. Pas besoin d'aide. Review à l'ouverture de la PR.
- Natan : Spring Boot en place dans `backend/`, connexion DB en cours, puis Compose et CI.
- Quentin : POC Kotlin qui se connecte à un serveur sur son PC, langue anglais/français interchangeable.
  Port 8080 fermé : réglé. Ne marche que sur le même réseau. Il pousse son POC.
- Sacha : GitHub Project, idées pour le frontend.
- Templates d'issues et de PR prêts : tout le monde crée ses tickets.

**Services**
- Gmail + Calendar = 1 service (Google). 4e : Notion (Sacha vérifie). Il manque un 5e.
- Services, actions, réactions et features figés d'ici la semaine prochaine, sans retour possible.

**Archi**
- 4 conteneurs : backend, frontend (React + nginx), Traefik, PostgreSQL. Spikes nginx et Traefik : Sacha.
- Java ↔ IA Python : HTTP + OpenAPI. Armand corrige la matrice et écrit l'ADR.
- Hooks : polling et webhooks. File d'exécution : une table en base.
- Chacun monte son squelette. #50 : routes par Armand, Swagger par Natan. Format du catalogue : Natan.

**Tickets**
- #51 : Natan + Sacha. #12 : tout le monde. #56 : plus tard. #57 : à la fin.

**Git**
- Commits : `feat: add X` ou `feat(scope): add X`, en minuscules.
- Reviews : 1 vers `dev`, 3 de `dev` vers `main`.
- On ne supprime ni `dev` ni les branches de regroupement, seulement les branches finales.
- Pas de push forcé, donc pas de rebase d'une branche déjà poussée. Utiliser `git merge dev` ou « Update branch ».

**À faire**
- Armand, Natan, Quentin : options et coûts de votre question dans `docs/architecture-questions.md`.
- Sacha : charte graphique, spikes nginx/Traefik, faisabilité Notion.
- Tous : trouver le 5e service.

**Prochaine réunion** : mercredi 09/12 au soir. Objectif : milestone MVP.
