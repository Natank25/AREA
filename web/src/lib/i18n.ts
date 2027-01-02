/*
** EPITECH PROJECT, 2026
** Area
** File description:
** i18n
*/

import { createContext, useContext } from 'react'

// All the texts of the web client, in two languages.
// The server gives the names and descriptions of the catalogue, and its errors. They stay in English.
const en = {
	loading: 'Loading...',
	language: 'Language',
	mainMenu: 'Main',
	workflows: 'Workflows',
	newWorkflow: 'New Workflow',
	builder: 'Builder',
	blocks: 'Blocks',
	openPanel: 'Open the block panel',
	addTo: 'Add the next Reaction to',
	summary: 'Summary',
	nothing: 'Nothing',
	confirmRemoveCondition: 'Remove the Condition? The Reactions of the "false" branch are removed too.',
	insert: 'Insert',
	configure: 'Configure',
	backToBlocks: 'Back to the blocks',
	addReactionStep: 'Add a Reaction',
	needName: 'Give the Workflow a name.',
	needAction: 'Choose an Action.',
	needReaction: 'Add a Reaction.',
	needSettings: 'Complete the blocks marked "Incomplete".',
	incomplete: 'Incomplete',
	showAll: 'Show all blocks',
	chooseBlock: 'Choose a block in the panel',
	added: 'Added',
	closePanel: 'Close the block panel',
	services: 'Services',
	notifications: 'Notifications',
	signIn: 'Sign in',
	signUp: 'Sign up',
	signOut: 'Sign out',
	signInHelp: 'Use your username and password.',
	signUpHelp: 'Create your account.',
	noAccount: 'No account?',
	hasAccount: 'Already have an account?',
	username: 'Username',
	usernameRule: '3 to 32 letters, digits, dots, hyphens or underscores',
	password: 'Password',
	unknownError: 'Unknown error',
	unreachable: 'The server cannot be reached.',
	requestFailed: 'The request failed',
	enabled: 'Enabled',
	disabled: 'Disabled',
	enable: 'Enable',
	disable: 'Disable',
	runNow: 'Run now',
	runStarted: 'Run started.',
	runs: 'Runs',
	noWorkflow: 'No Workflow yet.',
	createOne: 'Create one',
	noRun: 'No Run yet.',
	showSteps: 'Show steps',
	hideSteps: 'Hide steps',
	conditionTrue: 'condition true',
	conditionFalse: 'condition false',
	QUEUED: 'queued',
	RUNNING: 'running',
	SUCCEEDED: 'succeeded',
	FAILED: 'failed',
	CANCELLED: 'cancelled',
	SKIPPED: 'skipped',
	noNotification: 'No notification yet.',
	markAllRead: 'Mark all as read',
	unread: 'new',
	actions: 'Actions',
	reactions: 'Reactions',
	conditions: 'Conditions',
	settings: 'Settings',
	gives: 'Gives',
	nothingYet: 'No Action or Reaction yet.',
	connect: 'Connect',
	disconnect: 'Disconnect',
	connected: 'Connected',
	notConnected: 'Not connected',
	connectAgain: 'The connection expired. Connect the Service again.',
	connection: 'Connection',
	connectionDone: 'The Service is connected.',
	connectionRefused: 'You refused the connection on the page of the Service.',
	connectionFailed: 'The connection failed. Try again from the Services page.',
	backToServices: 'Back to the Services',
	dryRun: 'Preview the request',
	dryRunHint: 'Shows what this block would send, without sending it. It uses no quota.',
	dryRunResult: 'Request that the block would send',
	action: 'Action',
	condition: 'Condition',
	reaction: 'Reaction',
	type: 'Type',
	selectType: 'Select a type',
	optional: 'optional',
	default: 'Default',
	yes: 'Yes',
	no: 'No',
	remove: 'Remove',
	name: 'Name',
	noCondition: 'No Condition',
	oneCondition: 'One Condition with two branches',
	ifTrue: 'If true',
	ifFalse: 'If false',
	addReaction: 'Add a Reaction',
	save: 'Save',
	saved: 'Workflow saved.',
}

// The type makes the build fail when a French text is missing.
const fr: Record<keyof typeof en, string> = {
	loading: 'Chargement...',
	language: 'Langue',
	mainMenu: 'Principal',
	workflows: 'Workflows',
	newWorkflow: 'Nouveau Workflow',
	builder: 'Éditeur visuel',
	blocks: 'Blocs',
	openPanel: 'Ouvrir le panneau des blocs',
	addTo: 'Ajouter la prochaine Reaction à',
	summary: 'Résumé',
	nothing: 'Rien',
	confirmRemoveCondition: 'Retirer la Condition ? Les Reactions de la branche « faux » sont retirées aussi.',
	insert: 'Insérer',
	configure: 'Configurer',
	backToBlocks: 'Retour aux blocs',
	addReactionStep: 'Ajouter une Reaction',
	needName: 'Donnez un nom au Workflow.',
	needAction: 'Choisissez une Action.',
	needReaction: 'Ajoutez une Reaction.',
	needSettings: 'Complétez les blocs marqués « Incomplet ».',
	incomplete: 'Incomplet',
	showAll: 'Afficher tous les blocs',
	chooseBlock: 'Choisissez un bloc dans le panneau',
	added: 'Ajouté',
	closePanel: 'Fermer le panneau des blocs',
	services: 'Services',
	notifications: 'Notifications',
	signIn: 'Se connecter',
	signUp: 'Créer un compte',
	signOut: 'Se déconnecter',
	signInHelp: "Utilisez votre nom d'utilisateur et votre mot de passe.",
	signUpHelp: 'Créez votre compte.',
	noAccount: 'Pas de compte ?',
	hasAccount: 'Vous avez déjà un compte ?',
	username: "Nom d'utilisateur",
	usernameRule: "3 à 32 lettres, chiffres, points, traits d'union ou tirets bas",
	password: 'Mot de passe',
	unknownError: 'Erreur inconnue',
	unreachable: 'Le serveur est injoignable.',
	requestFailed: 'La requête a échoué',
	enabled: 'Activé',
	disabled: 'Désactivé',
	enable: 'Activer',
	disable: 'Désactiver',
	runNow: 'Lancer',
	runStarted: 'Exécution lancée.',
	runs: 'Exécutions',
	noWorkflow: "Aucun Workflow pour l'instant.",
	createOne: 'En créer un',
	noRun: "Aucune exécution pour l'instant.",
	showSteps: 'Voir les étapes',
	hideSteps: 'Masquer les étapes',
	conditionTrue: 'condition vraie',
	conditionFalse: 'condition fausse',
	QUEUED: 'en attente',
	RUNNING: 'en cours',
	SUCCEEDED: 'réussie',
	FAILED: 'échouée',
	CANCELLED: 'annulée',
	SKIPPED: 'ignorée',
	noNotification: "Aucune notification pour l'instant.",
	markAllRead: 'Tout marquer comme lu',
	unread: 'nouvelle',
	actions: 'Actions',
	reactions: 'Réactions',
	conditions: 'Conditions',
	settings: 'Réglages',
	gives: 'Fournit',
	nothingYet: "Aucune Action ni Réaction pour l'instant.",
	connect: 'Connecter',
	disconnect: 'Déconnecter',
	connected: 'Connecté',
	notConnected: 'Non connecté',
	connectAgain: 'La connexion a expiré. Connectez le Service à nouveau.',
	connection: 'Connexion',
	connectionDone: 'Le Service est connecté.',
	connectionRefused: 'Vous avez refusé la connexion sur la page du Service.',
	connectionFailed: 'La connexion a échoué. Réessayez depuis la page Services.',
	backToServices: 'Retour aux Services',
	dryRun: 'Voir la requête',
	dryRunHint: 'Montre ce que ce bloc enverrait, sans l\'envoyer. Cela ne compte pas dans le quota.',
	dryRunResult: 'Requête que le bloc enverrait',
	action: 'Action',
	condition: 'Condition',
	reaction: 'Réaction',
	type: 'Type',
	selectType: 'Choisissez un type',
	optional: 'facultatif',
	default: 'Par défaut',
	yes: 'Oui',
	no: 'Non',
	remove: 'Retirer',
	name: 'Nom',
	noCondition: 'Sans Condition',
	oneCondition: 'Une Condition avec deux branches',
	ifTrue: 'Si vrai',
	ifFalse: 'Si faux',
	addReaction: 'Ajouter une Réaction',
	save: 'Enregistrer',
	saved: 'Workflow enregistré.',
}

export type Language = 'en' | 'fr'
export type TextKey = keyof typeof en

const STORAGE_KEY = 'area.language'

// The language that the user chose. Without a choice: the language of the browser.
export function getLanguage(): Language {
	const saved = localStorage.getItem(STORAGE_KEY) ?? navigator.language
	return saved.startsWith('fr') ? 'fr' : 'en'
}

export function saveLanguage(language: Language) {
	localStorage.setItem(STORAGE_KEY, language)
}

// For code outside of a component, for example api.ts. A component uses useI18n.
export function translate(key: TextKey): string {
	return (getLanguage() === 'fr' ? fr : en)[key]
}

type I18n = { language: Language, setLanguage: (language: Language) => void, t: (key: TextKey) => string }

export const I18nContext = createContext<I18n | null>(null)

export function useI18n(): I18n {
	const i18n = useContext(I18nContext)
	if (!i18n) {
		throw new Error('useI18n must be used in I18nProvider')
	}
	return i18n
}
