/*
** EPITECH PROJECT, 2026
** Area
** File description:
** builder
*/

import type { Draft } from '@/lib/workflow'

// The kinds of block that the user can add.
export type BlockKind = 'action' | 'reaction'
export type Block = { kind: BlockKind, typeKey: string }

// The name of the data that a dragged block carries.
export const BLOCK_DATA = 'application/area-block'

// A Workflow has one Action: a new Action replaces the old one. A Reaction goes at the end.
export function addBlock(draft: Draft, { kind, typeKey }: Block, key: string): Draft {
	if (kind === 'action')
		return { ...draft, action: { key: 'action', typeKey, config: {} } }

	return { ...draft, reactions: [...draft.reactions, { key, typeKey, config: {} }] }
}
