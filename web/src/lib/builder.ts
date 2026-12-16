/*
** EPITECH PROJECT, 2026
** Area
** File description:
** builder
*/

import type { Capability } from '@/lib/catalog'
import type { Draft, Step } from '@/lib/workflow'

// The kinds of block that the user can add.
export type BlockKind = 'action' | 'condition' | 'reaction'
export type Block = { kind: BlockKind, typeKey: string }

// The name of the data that a dragged block carries.
export const BLOCK_DATA = 'application/area-block'

// The two lists of Reactions of a Draft. Without a Condition, only "reactions" is used.
export type Branch = 'reactions' | 'otherwise'

// Removes one block. The Action stays in the list, but empty: a Workflow always has one.
// Without the Condition, the "true" Reactions stay. The "false" Reactions are removed.
export function removeBlock(draft: Draft, key: string): Draft {
	if (key === draft.action.key)
		return { ...draft, action: { key, typeKey: '', config: {} } }
	if (key === draft.condition?.key)
		return { ...draft, condition: null, otherwise: [] }

	const keep = (step: Step) => step.key !== key

	return { ...draft, reactions: draft.reactions.filter(keep), otherwise: draft.otherwise.filter(keep) }
}

// A Workflow has one Action and one Condition at most: a new one replaces the old one.
// A Reaction goes at the end of a branch.
export function addBlock(draft: Draft, { kind, typeKey }: Block, key: string, branch: Branch = 'reactions'): Draft {
	if (kind === 'action')
		return { ...draft, action: { key: 'action', typeKey, config: {} } }
	if (kind === 'condition')
		return { ...draft, condition: { key: 'condition', typeKey, config: {} } }

	return { ...draft, [branch]: [...draft[branch], { key, typeKey, config: {} }] }
}

// Where one node goes on the canvas, and the node above it.
export type Place = {
	id: string
	x: number
	y: number
	source?: string
	// A block has a step. A "+" has a branch.
	step?: Step
	add?: Branch
	// The first link of a branch of the Condition.
	starts?: Branch
}

const ROW = 100
// The distance between the center and one branch.
const SIDE = 150

// The Action at the top, then the Condition, then one column for each branch.
export function layout({ action, condition, reactions, otherwise }: Draft): Place[] {
	const places: Place[] = [{ id: action.key, x: 0, y: 0, step: action }]
	if (condition)
		places.push({ id: condition.key, x: 0, y: ROW, source: action.key, step: condition })
	const top = places[places.length - 1]

	function column(steps: Step[], branch: Branch, x: number) {
		let source = top.id
		let y = top.y
		let starts = condition ? branch : undefined
		for (const step of steps) {
			y += ROW
			places.push({ id: step.key, x, y, source, step, starts })
			source = step.key
			starts = undefined
		}
		// The "+" shows after the Action is chosen.
		if (action.typeKey)
			places.push({ id: `add-${branch}`, x, y: y + ROW, source, add: branch, starts })
	}

	column(reactions, 'reactions', condition ? -SIDE : 0)
	if (condition)
		column(otherwise, 'otherwise', SIDE)

	return places
}

// A block is complete when it has a type and a value for each required setting.
export function isComplete(step: Step, capability?: Capability): boolean {
	if (!capability)
		return false

	return capability.parameters.every((parameter) => !parameter.required || (step.config[parameter.key] ?? '') !== '')
}
