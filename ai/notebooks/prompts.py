"""Shared prompts used by the Ollama benchmark notebooks."""


def classification_prompt(example: dict[str, str]) -> str:
	return (
		"Classify the e-mail for an automation that alerts a team about messages needing immediate action. "
		'Return exactly one JSON object with one field: {"category":"urgent"} or {"category":"normal"}. '
		"Urgent means a current issue needs prompt action to prevent or limit real impact, or a deadline requires action today. "
		"Resolved or historical incidents, negated alerts, and routine requests are normal unless a current urgent action is needed. "
		"Do not classify by the word urgent alone. The email may be in English or French. "
		"Do not explain.\nEMAIL:\n" + example["text"]
	)


def summarization_prompt(example: dict[str, str]) -> str:
	return (
		"Summarize the email in the same language as the email, in at most two concise sentences. "
		"Preserve the main issue or request, impact, and important actions/deadlines. Do not invent facts. "
		"Return exactly one JSON object with one string field named summary. Do not add commentary.\nEMAIL:\n"
		+ example["text"]
	)
