/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Builder
*/

import { Background, Controls, ReactFlow, type Edge, type ReactFlowInstance } from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { useEffect, useRef, useState, type DragEvent, type FormEvent } from 'react'
import { AddNode, BlockNode, type AddFlowNode, type BlockFlowNode } from '@/components/BlockNode'
import { BlockPanel } from '@/components/BlockPanel'
import { StepFields } from '@/components/StepFields'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { api } from '@/lib/api'
import { addBlock, BLOCK_DATA, isComplete, layout, removeBlock, type Block, type Branch } from '@/lib/builder'
import { useCatalog } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'
import { toNodes, type Draft, type Step } from '@/lib/workflow'

// A node with a fixed size shows immediately. React Flow does not have to measure it.
const NODE = { width: 260, height: 60 }
const ADD = { width: 260, height: 40 }

// Define this outside of the component: React Flow needs the same object each time.
const nodeTypes = { block: BlockNode, add: AddNode }

type FlowNode = BlockFlowNode | AddFlowNode

export default function Builder() {
	const { t } = useI18n()
	const { catalog, error } = useCatalog()
	const [draft, setDraft] = useState<Draft>({
		name: '',
		action: { key: 'action', typeKey: '', config: {} },
		condition: null,
		reactions: [],
		otherwise: [],
	})
	// The right panel: open or closed, the block with open settings, and the kind to show.
	const [open, setOpen] = useState(false)
	const [selected, setSelected] = useState<string>()
	const [only, setOnly] = useState<'action' | 'reaction'>()
	const [target, setTarget] = useState<Branch>('reactions')
	const [added, setAdded] = useState('')
	const [saved, setSaved] = useState(false)
	const [pending, setPending] = useState(false)
	const [saveError, setSaveError] = useState<string>()
	const flow = useRef<ReactFlowInstance<FlowNode>>(null)
	const lastReaction = useRef(0)

	const actions = catalog?.services.flatMap((service) => service.actions) ?? []
	const reactionTypes = catalog?.services.flatMap((service) => service.reactions) ?? []
	const conditions = catalog?.conditions ?? []
	const steps = [draft.action, ...(draft.condition ? [draft.condition] : []), ...draft.reactions, ...draft.otherwise]
	const kindOf = (step: Step) => step.key === draft.action.key ? 'action' : step.key === draft.condition?.key ? 'condition' : 'reaction'
	const typesOf = (step: Step) => ({ action: actions, condition: conditions, reaction: reactionTypes })[kindOf(step)]
	const capabilityOf = (step: Step) => typesOf(step).find((item) => item.key === step.typeKey)
	const nameOf = (step: Step) => capabilityOf(step)?.name ?? t('chooseBlock')

	// Each change hides the result of the last save.
	function change(next: (current: Draft) => Draft) {
		setDraft(next)
		setSaved(false)
		setSaveError(undefined)
	}

	function showList(kind?: 'action' | 'reaction') {
		setSelected(undefined)
		setOnly(kind)
		setOpen(true)
	}

	function showSettings(key: string) {
		setSelected(key)
		setOpen(true)
	}

	function add(block: Block, branch: Branch = target) {
		const key = block.kind === 'reaction' ? `reaction_${++lastReaction.current}` : block.kind === 'condition' ? 'condition' : draft.action.key
		change((current) => addBlock(current, block, key, current.condition ? branch : 'reactions'))
		setAdded([...actions, ...conditions, ...reactionTypes].find((item) => item.key === block.typeKey)?.name ?? '')
		// As in Power Automate, the settings of the new block open.
		showSettings(key)
	}

	function remove(key: string) {
		// The "false" Reactions have no place without the Condition: ask first.
		if (key === draft.condition?.key && draft.otherwise.length > 0 && !window.confirm(t('confirmRemoveCondition')))
			return
		change((current) => removeBlock(current, key))
		if (key === draft.condition?.key)
			setTarget('reactions')
		setSelected(undefined)
		setOnly(undefined)
	}

	function drop(event: DragEvent) {
		// Only a block can drop here: see "onDragOver".
		const data = event.dataTransfer.getData(BLOCK_DATA)
		if (!data)
			return
		event.preventDefault()
		// A block dropped on the right side goes in the "false" branch.
		const point = flow.current?.screenToFlowPosition({ x: event.clientX, y: event.clientY })
		add(JSON.parse(data) as Block, point && point.x > NODE.width / 2 ? 'otherwise' : 'reactions')
	}

	const places = layout(draft)
	const nodes: FlowNode[] = places.map(({ id, x, y, step, add: branch }) => {
		if (!step) {
			const onAdd = () => {
				setTarget(branch as Branch)
				showList('reaction')
			}
			return { id, type: 'add', position: { x, y }, data: { label: t('addReactionStep'), onAdd }, ...ADD }
		}
		return {
			id,
			type: 'block',
			position: { x, y },
			data: {
				kind: t(kindOf(step)),
				name: nameOf(step),
				warning: step.typeKey && !isComplete(step, capabilityOf(step)) ? t('incomplete') : undefined,
				selected: selected === step.key,
				openLabel: t('configure'),
				removeLabel: t('remove'),
				onOpen: () => step.typeKey ? showSettings(step.key) : showList('action'),
				onRemove: step.typeKey ? () => remove(step.key) : undefined,
			},
			...NODE,
		}
	})
	// Each node links to the node above it. The first link of a branch says "If true" or "If false".
	const edges: Edge[] = places.filter((place) => place.source).map(({ id, source, starts }) => ({
		id,
		source: source as string,
		target: id,
		type: 'smoothstep',
		label: starts && t(starts === 'reactions' ? 'ifTrue' : 'ifFalse'),
	}))

	// Show all the nodes again when their number changes.
	useEffect(() => {
		void flow.current?.fitView({ maxZoom: 1 })
	}, [nodes.length])

	// What the user must do before the save.
	const missing = [
		!draft.name.trim() && t('needName'),
		!draft.action.typeKey && t('needAction'),
		draft.reactions.length + draft.otherwise.length === 0 && t('needReaction'),
		steps.some((step) => step.typeKey && !isComplete(step, capabilityOf(step))) && t('needSettings'),
	].filter(Boolean)

	async function save(event: FormEvent) {
		event.preventDefault()
		if (missing.length > 0)
			return
		setSaveError(undefined)
		setPending(true)
		try {
			await api('/workflows', { method: 'POST', body: { name: draft.name, nodes: toNodes(draft) } })
			setSaved(true)
		} catch (failure) {
			setSaveError((failure as Error).message)
		} finally {
			setPending(false)
		}
	}

	// A block can read the Action, and the Reactions above it in the same branch.
	function referencesFor(step: Step) {
		const column = draft.otherwise.some((item) => item.key === step.key) ? draft.otherwise : draft.reactions
		const position = column.findIndex((item) => item.key === step.key)
		const above = step.key === draft.action.key ? [] : [draft.action, ...column.slice(0, Math.max(position, 0))]

		return above.flatMap((previous) => (capabilityOf(previous)?.outputs ?? []).map((output) => `{{ ${previous.key}.${output.key} }}`))
	}

	// Replaces the block that has the same key, in any place of the Workflow.
	function update(next: Step) {
		const replace = (item: Step) => item.key === next.key ? next : item
		change((current) => ({
			...current,
			action: replace(current.action),
			condition: current.condition && replace(current.condition),
			reactions: current.reactions.map(replace),
			otherwise: current.otherwise.map(replace),
		}))
	}

	// One line of the summary: the name of the block and its settings.
	function describe(step: Step) {
		const values = (capabilityOf(step)?.parameters ?? [])
			.filter((parameter) => (step.config[parameter.key] ?? '') !== '')
			.map((parameter) => `${parameter.name}: ${step.config[parameter.key]}`)

		return values.length > 0 ? `${nameOf(step)} (${values.join(', ')})` : nameOf(step)
	}

	const list = (items: Step[]) => items.map(describe).join(', ') || t('nothing')
	const summary = [
		[t('action'), draft.action.typeKey ? describe(draft.action) : t('nothing')],
		...(draft.condition
			? [[t('condition'), describe(draft.condition)], [t('ifTrue'), list(draft.reactions)], [t('ifFalse'), list(draft.otherwise)]]
			: [[t('reactions'), list(draft.reactions)]]),
	]

	const step = steps.find((item) => item.key === selected)
	const settings = step?.typeKey ? (
		<StepFields key={step.key} title={t(kindOf(step))} step={step} capabilities={typesOf(step)} references={referencesFor(step)} onChange={update} />
	) : undefined

	return (
		<main className="mx-auto max-w-6xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('newWorkflow')}</h1>
			<form onSubmit={save} className="mb-3 flex flex-wrap items-end gap-3">
				<div className="min-w-60 flex-1">
					<Label htmlFor="name" className="mb-1">{t('name')}</Label>
					<Input id="name" maxLength={100} value={draft.name} onChange={(event) => change((current) => ({ ...current, name: event.target.value }))} />
				</div>
				<Button type="submit" disabled={missing.length > 0 || pending || saved}>{t('save')}</Button>
			</form>
			{missing.length > 0 && <p className="mb-2 text-sm text-muted-foreground">{missing.join(' ')}</p>}
			{saveError && <p role="alert" className="mb-2 text-destructive">{saveError}</p>}
			{saved && <p role="status" className="mb-2">{t('saved')}</p>}
			<details className="mb-3 text-sm">
				<summary className="cursor-pointer font-semibold">{t('summary')}</summary>
				<dl className="mt-1">
					{summary.map(([term, text]) => (
						<div key={term} className="flex gap-2">
							<dt className="font-medium">{term}:</dt>
							<dd className="min-w-0 break-words">{text}</dd>
						</div>
					))}
				</dl>
			</details>
			<div className="flex h-[65vh] overflow-hidden rounded-lg border border-border">
				{/* React Flow fills its parent. The parent must have a size. */}
				<div className="min-w-0 flex-1" onDragOver={(event) => { if (event.dataTransfer.types.includes(BLOCK_DATA)) event.preventDefault() }} onDrop={drop}>
					<ReactFlow
						nodes={nodes}
						edges={edges}
						nodeTypes={nodeTypes}
						// The builder places and links the blocks itself.
						nodesDraggable={false}
						nodesConnectable={false}
						nodesFocusable={false}
						edgesFocusable={false}
						onInit={(instance) => { flow.current = instance }}
						fitView
						fitViewOptions={{ maxZoom: 1 }}
					>
						<Background />
						<Controls showInteractive={false} />
					</ReactFlow>
				</div>
				<BlockPanel
					catalog={catalog}
					error={error}
					open={open}
					onToggle={() => setOpen(!open)}
					onAdd={(block) => add(block)}
					only={only}
					branch={draft.condition ? target : undefined}
					onBranch={setTarget}
					onShowAll={() => setOnly(undefined)}
					settings={settings}
					onBack={() => showList()}
				/>
			</div>
			{/* A screen reader reads this text after each new block. */}
			<p role="status" className="sr-only">{added && `${t('added')}: ${added}`}</p>
		</main>
	)
}
