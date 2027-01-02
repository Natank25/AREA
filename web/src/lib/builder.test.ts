/*
** EPITECH PROJECT, 2026
** Area
** File description:
** builder.test
*/

import { describe, expect, it } from 'vitest'
import { addBlock, isComplete, layout, removeBlock } from '@/lib/builder'
import type { Draft } from '@/lib/workflow'

const empty: Draft = { name: '', action: { key: 'action', typeKey: '', config: {} }, condition: null, reactions: [], otherwise: [] }

describe('addBlock', () => {
	it('replaces the Action', () => {
		const draft = addBlock(addBlock(empty, { kind: 'action', typeKey: 'area.manual' }, ''), { kind: 'action', typeKey: 'timer.every' }, '')

		expect(draft.action.typeKey).toBe('timer.every')
		expect(draft.reactions).toEqual([])
	})

	it('puts each Reaction at the end', () => {
		const block = { kind: 'reaction', typeKey: 'area.notify' } as const
		const draft = addBlock(addBlock(empty, block, 'reaction_1'), block, 'reaction_2')

		expect(draft.reactions.map((step) => step.key)).toEqual(['reaction_1', 'reaction_2'])
	})
})

describe('removeBlock', () => {
	it('removes a Reaction, and only this one', () => {
		const block = { kind: 'reaction', typeKey: 'area.notify' } as const
		const draft = removeBlock(addBlock(addBlock(empty, block, 'reaction_1'), block, 'reaction_2'), 'reaction_1')

		expect(draft.reactions.map((step) => step.key)).toEqual(['reaction_2'])
	})

	it('empties the Action', () => {
		const draft = removeBlock(addBlock(empty, { kind: 'action', typeKey: 'area.manual' }, ''), 'action')

		expect(draft.action).toEqual(empty.action)
	})
})

describe('isComplete', () => {
	const notify = { key: 'area.notify', name: '', description: '', category: 'area', type: 'reaction' as const, tags: [], dryRun: false, outputs: [], parameters: [{ key: 'title', name: '', type: 'string', required: true, description: '' }] }

	it('needs each required setting', () => {
		expect(isComplete({ key: 'r', typeKey: 'area.notify', config: {} }, notify)).toBe(false)
		expect(isComplete({ key: 'r', typeKey: 'area.notify', config: { title: 'Hello' } }, notify)).toBe(true)
	})

	it('needs a type', () => {
		expect(isComplete({ key: 'r', typeKey: '', config: {} })).toBe(false)
	})
})

describe('Condition', () => {
	const notify = { kind: 'reaction', typeKey: 'area.notify' } as const
	const started = addBlock(empty, { kind: 'action', typeKey: 'area.manual' }, '')
	const branched = addBlock(addBlock(addBlock(started, { kind: 'condition', typeKey: 'area.contains' }, ''), notify, 'reaction_1'), notify, 'reaction_2', 'otherwise')

	it('puts a Reaction in the chosen branch', () => {
		expect(branched.reactions.map((step) => step.key)).toEqual(['reaction_1'])
		expect(branched.otherwise.map((step) => step.key)).toEqual(['reaction_2'])
	})

	it('keeps only the "true" branch when it is removed', () => {
		const draft = removeBlock(branched, 'condition')

		expect(draft.condition).toBeNull()
		expect(draft.reactions).toHaveLength(1)
		expect(draft.otherwise).toEqual([])
	})

	it('gives one column and one "+" to each branch', () => {
		const places = layout(branched)

		expect(places.map((place) => place.id)).toEqual(['action', 'condition', 'reaction_1', 'add-reactions', 'reaction_2', 'add-otherwise'])
		expect(places.filter((place) => place.starts).map((place) => [place.id, place.source])).toEqual([['reaction_1', 'condition'], ['reaction_2', 'condition']])
	})
})
