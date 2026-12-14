/*
** EPITECH PROJECT, 2026
** Area
** File description:
** workflow.test
*/

import { describe, expect, it } from 'vitest'
import { toNodes, type Draft, type Step } from './workflow'

const step = (key: string, config: Step['config'] = {}): Step => ({ key, typeKey: `test.${key}`, config })

// An empty form. "part" replaces the fields that a test needs.
const draft = (part: Partial<Draft>): Draft => ({
	name: 'test',
	action: step('action'),
	condition: null,
	reactions: [],
	otherwise: [],
	...part,
})

// toNodes changes the Workflow form into the list of linked nodes for the server.
// These tests check the links and the settings in that list.
describe('toNodes', () => {
	// Test: a Workflow with one Action and four Reactions, without a Condition.
	// Expected: Action, then Reaction 1, 2, 3 and 4, in this order. The last one has no next node.
	it('links four Reactions one after the other', () => {
		const nodes = toNodes(draft({ reactions: [step('r1'), step('r2'), step('r3'), step('r4')] }))

		expect(nodes.map((node) => [node.key, node.nextNodeKey])).toEqual(
			[['action', 'r1'], ['r1', 'r2'], ['r2', 'r3'], ['r3', 'r4'], ['r4', undefined]],
		)
	})

	// Test: a Workflow with a Condition and one Reaction in each branch.
	// Expected: the Action goes to the Condition. The Condition knows the "true" node and the "false" node.
	it('gives the Condition one branch for true and one for false', () => {
		const nodes = toNodes(draft({ condition: step('condition'), reactions: [step('yes')], otherwise: [step('no')] }))

		expect(nodes[0].nextNodeKey).toBe('condition')
		expect(nodes[1]).toMatchObject({ kind: 'condition', trueNodeKey: 'yes', falseNodeKey: 'no' })
	})

	// Test: a Condition with a Reaction for "true" and nothing for "false".
	// Expected: the "false" branch has no node. The Workflow stops there.
	it('accepts an empty false branch', () => {
		const nodes = toNodes(draft({ condition: step('condition'), reactions: [step('yes')] }))

		expect(nodes[1].falseNodeKey).toBeUndefined()
	})

	// Test: a Reaction with one filled field, one empty field and one "No" choice.
	// Expected: the empty field is not sent. "No" stays a boolean, not a text.
	it('removes empty settings and keeps booleans', () => {
		const nodes = toNodes(draft({ reactions: [step('r1', { title: 'Hello', body: '', ignoreCase: false })] }))

		expect(nodes[1].config).toEqual({ title: 'Hello', ignoreCase: false })
	})
})
