/*
** EPITECH PROJECT, 2026
** Area
** File description:
** catalog-fr
*/

// The server sends the catalogue in English only. This table gives the French text of each sentence.
// A sentence that is not in this table stays in English. A new node of the server still appears.
export const catalogFr: Record<string, string> = {
	'Built-in AREA events and notifications.': 'Événements et notifications intégrés à AREA.',
	'Manual start': 'Démarrage manuel',
	'Starts the workflow when a user runs it from AREA. The input sent with the run is the output.': 'Démarre le Workflow quand un utilisateur le lance depuis AREA. Les données envoyées au lancement deviennent la sortie.',
	'Send notification': 'Envoyer une notification',
	'Sends a notification to the owner of the workflow.': 'Envoie une notification au propriétaire du Workflow.',
	'Title': 'Titre',
	'Notification title; text longer than 200 characters is cut.': 'Titre de la notification. Au-delà de 200 caractères, le texte est coupé.',
	'Body': 'Message',
	'Notification text; text longer than 4000 characters is cut.': 'Texte de la notification. Au-delà de 4000 caractères, le texte est coupé.',
	'Identifier of the notification sent.': 'Identifiant de la notification envoyée.',
	'Google account connection.': 'Connexion à un compte Google.',
	'Deezer track previews.': 'Extraits de morceaux Deezer.',
	'Play a sound': 'Jouer un son',
	'Provides a Deezer track preview that can be played from the web run history.': "Fournit un extrait Deezer écoutable depuis l'historique web des exécutions.",
	'Track ID': 'Identifiant du morceau',
	'Numeric Deezer track ID.': 'Identifiant numérique du morceau Deezer.',
	'Preview': 'Extrait',
	'URL of the Deezer audio preview.': "Adresse de l'extrait audio Deezer.",
	'Title of the track.': 'Titre du morceau.',
	'Artist': 'Artiste',
	'Artist of the track.': 'Artiste du morceau.',
	'Timer': 'Minuteur',
	'Starts workflows on a schedule.': 'Démarre des Workflows à heure fixe.',
	'Interval elapsed': 'Intervalle écoulé',
	'Starts the workflow every time the configured interval elapses.': "Démarre le Workflow à chaque fois que l'intervalle choisi est écoulé.",
	'Interval': 'Intervalle',
	'ISO-8601 duration of at least one second, such as PT1H.': "Durée au format ISO-8601, d'au moins une seconde, par exemple PT1H.",
	'Scheduled at': 'Prévu à',
	'When the run was planned, as an ISO-8601 instant.': "Heure prévue de l'exécution, au format ISO-8601.",
	'Fired at': 'Démarré à',
	'When the run started, as an ISO-8601 instant.': "Heure de début de l'exécution, au format ISO-8601.",
	'Text contains': 'Le texte contient',
	'Selects the true branch when a text contains another text, and the false branch otherwise.': 'Prend la branche « vrai » quand un texte en contient un autre, sinon la branche « faux ».',
	'Text': 'Texte',
	'Text to search, such as an action output.': "Texte à examiner, par exemple une valeur de l'Action.",
	'Searched text': 'Texte recherché',
	'Text to look for.': 'Texte à trouver.',
	'Ignore case': 'Ignorer la casse',
	'Whether case is ignored; defaults to true.': 'Ignore les majuscules et minuscules. Oui par défaut.',
	'Result': 'Résultat',
	'Whether the true branch was selected.': 'Indique si la branche « vrai » a été prise.',
}
