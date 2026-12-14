/*
** EPITECH PROJECT, 2026
** Area
** File description:
** workflow
*/

// The settings of a node. A boolean setting is a true boolean: the server rejects the text "false".
export type Config = Record<string, string | boolean>

// A step is one node of the form: an Action, a Condition or a Reaction.
// The key names the node. A later node reads its values with {{ key.value }}.
export type Step = { key: string, typeKey: string, config: Config }

export type Draft = {
	name: string
	action: Step
	condition: Step | null
	// With a Condition, these Reactions run when it is true. Without a Condition, they always run.
	reactions: Step[]
	// These Reactions run when the Condition is false.
	otherwise: Step[]
}

export type NodeRequest = {
	key: string
	kind: 'action' | 'condition' | 'reaction'
	typeKey: string
	config: Config
	nextNodeKey?: string
	trueNodeKey?: string
	falseNodeKey?: string
}

// An empty field is not a setting: do not send it, so the server can use its default value.
function node(kind: NodeRequest['kind'], step: Step): NodeRequest {
	const config = Object.fromEntries(Object.entries(step.config).filter(([, value]) => value !== ''))

	return { key: step.key, kind, typeKey: step.typeKey, config }
}

// The Reactions of one branch run one after the other.
function chain(steps: Step[]): NodeRequest[] {
	return steps.map((step, index) => ({ ...node('reaction', step), nextNodeKey: steps[index + 1]?.key }))
}

// Changes the form into the list of linked nodes that the server expects.
export function toNodes({ action, condition, reactions, otherwise }: Draft): NodeRequest[] {
	if (!condition)
		return [{ ...node('action', action), nextNodeKey: reactions[0]?.key }, ...chain(reactions)]

	return [
		{ ...node('action', action), nextNodeKey: condition.key },
		{ ...node('condition', condition), trueNodeKey: reactions[0]?.key, falseNodeKey: otherwise[0]?.key },
		...chain(reactions),
		...chain(otherwise),
	]
}
