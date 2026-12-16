/*
** EPITECH PROJECT, 2026
** Area
** File description:
** builder
*/

import type { Capability } from '@/lib/catalog'
import type { Draft, Step } from '@/lib/workflow'

// The kinds of block that the user can add.
export type BlockKind = 'action' | 'reaction'
export type Block = { kind: BlockKind, typeKey: string }

// The name of the data that a dragged block carries.
export const BLOCK_DATA = 'application/area-block'

// Removes one block. The Action stays in the list, but empty: a Workflow always has one.
export function removeBlock(draft: Draft, key: string): Draft {
	if (key === draft.action.key)
		return { ...draft, action: { key, typeKey: '', config: {} } }

	return { ...draft, reactions: draft.reactions.filter((step) => step.key !== key) }
}

// A Workflow has one Action: a new Action replaces the old one. A Reaction goes at the end.
export function addBlock(draft: Draft, { kind, typeKey }: Block, key: string): Draft {
	if (kind === 'action')
		return { ...draft, action: { key: 'action', typeKey, config: {} } }

	return { ...draft, reactions: [...draft.reactions, { key, typeKey, config: {} }] }
}

// A block is complete when it has a type and a value for each required setting.
export function isComplete(step: Step, capability?: Capability): boolean {
	if (!capability)
		return false

	return capability.parameters.every((parameter) => !parameter.required || (step.config[parameter.key] ?? '') !== '')
}
