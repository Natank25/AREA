**Compte rendu de la réunion POST-Défense du 01/12**

**Durée**
- 3h (16h20 à 19h20)

**Organisation**

D'ici demain MAX :
- GitHub Project :
    - Milestones : Armand.
    - Pousser les documents utiles :
        - Excel : Quentin.
        - Spikes : Sacha, Quentin, Natan.
        - Architecture : Natan, Armand.
        - Matrices de sélection : chacun pour son domaine.
    - Fichier global répertoriant tous les choix : Natan.
    - Fichiers de choix de techno par domaine, avec matrice de sélection et résumé du choix (cf. documents utiles).
    - Pousser les spikes terminés (web et Android) : Sacha, Natan, Quentin.

D'ici la fin de la semaine (à finir pour la réunion de lundi) :
- Code :
    - Architecture faite et codée.
    - Minimum 1 trigger et 1 action simples pour prouver que ça fonctionne (trigger déclenché dans le code).
    - Choisir les features et les actions/réactions.
- Triggers déjà choisis :
    - Manual trigger.
    - Scheduled trigger.
    - Réception de mail.
- Actions déjà choisies :
    - Notifications.
    - Envoi de mail.

En cas de nouvelles features simultanées :
- La branche A est mergée dans DEV.
- La branche B est rebasée sur DEV, puis mergée dans DEV.

**Choix architecturaux**
- Base de données : une seule base, PostgreSQL.
- Architecture : monolithe modulaire + workers.

**Fonctionnement global d'un workflow**
- Un événement correspond à un appel API : trigger + id du workflow.
- Il est ajouté dans une liste d'exécution (Redis par exemple).
- Le serveur exécute les workflows dans l'ordre, stocke les données, puis renvoie la réponse au client via l'API.

**Fin du MVP**
- Faire une diapo de présentation du MVP (nos choix, organisation, etc.) avec une démonstration live.

**Prochaine réunion**
- 02/12 à 17h30.