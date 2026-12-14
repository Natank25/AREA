/*
** EPITECH PROJECT, 2026
** Area
** File description:
** workflow
*/

// The settings of a node. The server refuses the text "false" as a boolean.
export type Config = Record<string, string | boolean>

// A step is one node of the form: an Action, a Condition or a Reaction.
// The key names the node. A later node reads its values with {{ key.value }}.
export type Step = { key: string, typeKey: string, config: Config }

export type Draft = {
	name: string
	action: Step
	condition: Step | null
	// With a Condition: the true branch. Without a Condition: all the Reactions.
	reactions: Step[]
	// The false branch of the Condition.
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

// Do not send an empty field. Then the server uses its default value.
function node(kind: NodeRequest['kind'], step: Step): NodeRequest {
	const config = Object.fromEntries(Object.entries(step.config).filter(([, value]) => value !== ''))

	return { key: step.key, kind, typeKey: step.typeKey, config }
}

// The Reactions of one branch run one after the other.
function chain(steps: Step[]): NodeRequest[] {
	// "..." copies the fields of an object, or the items of a list.
	// Here: copy each Reaction node, then add the key of the next Reaction.
	return steps.map((step, index) => ({ ...node('reaction', step), nextNodeKey: steps[index + 1]?.key }))
}

// Changes the form into the list of linked nodes that the server expects.
export function toNodes({ action, condition, reactions, otherwise }: Draft): NodeRequest[] {
	// Without a Condition: the Action, linked to the first Reaction, then all the Reactions.
	if (!condition)
		return [{ ...node('action', action), nextNodeKey: reactions[0]?.key }, ...chain(reactions)]

	// With a Condition, one list: the Action, the Condition, the "true" Reactions, the "false" Reactions.
	return [
		{ ...node('action', action), nextNodeKey: condition.key },
		{ ...node('condition', condition), trueNodeKey: reactions[0]?.key, falseNodeKey: otherwise[0]?.key },
		...chain(reactions),
		...chain(otherwise),
	]
}
