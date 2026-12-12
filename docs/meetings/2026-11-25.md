**Compte rendu de la réunion du 25/11**

**Rôles**
- Armand : IA et SEC.
- Quentin : mobile et ENG.
- Natan : ENG et backend.
- Sacha : IA, frontweb et UX/UI du mobile.
- Tout le monde touche un peu au backe.

**Décisions**
- Persistance : PostgreSQL, à confirmer par un spike.
- Front web : React probable, à confirmer par un spike.

**Spikes à faire**
- Natan : Rust (back).
- Quentin : mobile.
- Sacha : front web.

**Idées de services**
- Digest mail (Armand) :
    - Action : timer quotidien ou hebdomadaire à 8h, configurable.
    - Service : Outlook ou Gmail en OAuth2.
    - Chaîne : récupérer les mails, condition (plus de N non lus ?), résumer, puis DM Discord ou Teams, note ou événement de calendrier.
    - Documenter l'identification d'une occurrence (utilisateur + date) et le comportement après un crash serveur.
- GitHub (Quentin) : action « nouvelle issue sur le repo », réaction « créer une issue ».
- Interne (Natan) : action bouton dans l'interface (simple, liste déroulante, texte optionnel), réaction notification sur nos services.

**Features souhaitées**
- Armand : AI-NODE (3), AI-GUARD (2), AI-EVAL (2), SEC-GDPR (2). Total 9.
- Quentin : ENG-ADR (1), ENG-TEMPLATES (3), SYS-BACKUP (2), SYS-HEALTH (1), SYS-SECRETS (1). Total 8.
- Natan : à préciser.
- Sacha : à préciser.

**Plannification**
- Natan et Armand sont en Astek.
- Quentin est en projet professionnalisant et préfère qu'on lui assigne des tâches.
- Sacha est en part-time.

**Prochaine réunion**
- Lundi 30 novembre