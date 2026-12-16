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
import { addBlock, BLOCK_DATA, isComplete, removeBlock, type Block, type BlockKind } from '@/lib/builder'
import { useCatalog } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'
import { toNodes, type Draft, type Step } from '@/lib/workflow'

// A node with a fixed size shows immediately. React Flow does not have to measure it.
const NODE = { width: 260, height: 60 }
const ADD = { width: 260, height: 40 }
const GAP = 100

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
	const [only, setOnly] = useState<BlockKind>()
	const [added, setAdded] = useState('')
	const [saved, setSaved] = useState(false)
	const [pending, setPending] = useState(false)
	const [saveError, setSaveError] = useState<string>()
	const flow = useRef<ReactFlowInstance<FlowNode>>(null)
	const lastReaction = useRef(0)

	const actions = catalog?.services.flatMap((service) => service.actions) ?? []
	const reactionTypes = catalog?.services.flatMap((service) => service.reactions) ?? []
	const steps = [draft.action, ...draft.reactions]
	const typesOf = (step: Step) => step.key === draft.action.key ? actions : reactionTypes
	const capabilityOf = (step: Step) => typesOf(step).find((item) => item.key === step.typeKey)

	function change(next: (current: Draft) => Draft) {
		setDraft(next)
		setSaved(false)
		setSaveError(undefined)
	}

	function showList(kind?: BlockKind) {
		setSelected(undefined)
		setOnly(kind)
		setOpen(true)
	}

	function showSettings(key: string) {
		setSelected(key)
		setOpen(true)
	}

	function add(block: Block) {
		const key = block.kind === 'reaction' ? `reaction_${++lastReaction.current}` : draft.action.key
		change((current) => addBlock(current, block, key))
		setAdded([...actions, ...reactionTypes].find((item) => item.key === block.typeKey)?.name ?? '')
		// As in Power Automate, the settings of the new block open.
		showSettings(key)
	}

	function remove(key: string) {
		change((current) => removeBlock(current, key))
		setSelected(undefined)
		setOnly(undefined)
	}

	function drop(event: DragEvent) {
		// Only a block can drop here: see "onDragOver".
		const data = event.dataTransfer.getData(BLOCK_DATA)
		if (!data)
			return
		event.preventDefault()
		add(JSON.parse(data) as Block)
	}

	const nodes: FlowNode[] = steps.map((step, index) => ({
		id: step.key,
		type: 'block',
		position: { x: 0, y: index * GAP },
		data: {
			kind: t(index ? 'reaction' : 'action'),
			name: capabilityOf(step)?.name ?? t('chooseBlock'),
			warning: step.typeKey && !isComplete(step, capabilityOf(step)) ? t('incomplete') : undefined,
			selected: selected === step.key,
			openLabel: t('configure'),
			removeLabel: t('remove'),
			onOpen: () => step.typeKey ? showSettings(step.key) : showList('action'),
			onRemove: step.typeKey ? () => remove(step.key) : undefined,
		},
		...NODE,
	}))
	// The "+" shows after the Action is chosen.
	if (draft.action.typeKey)
		nodes.push({ id: 'add', type: 'add', position: { x: 0, y: steps.length * GAP }, data: { label: t('addReactionStep'), onAdd: () => showList('reaction') }, ...ADD })
	// Each node links to the node below it.
	const edges: Edge[] = nodes.slice(1).map((node, index) => ({ id: node.id, source: nodes[index].id, target: node.id }))

	// Show all the nodes again when their number changes.
	useEffect(() => {
		void flow.current?.fitView({ maxZoom: 1 })
	}, [nodes.length])

	// What the user must do before the save.
	const missing = [
		!draft.name.trim() && t('needName'),
		!draft.action.typeKey && t('needAction'),
		draft.reactions.length === 0 && t('needReaction'),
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
			// Show the message of the server.
			setSaveError((failure as Error).message)
		} finally {
			setPending(false)
		}
	}

	// The settings of the selected block.
	const index = steps.findIndex((step) => step.key === selected)
	const step = steps[index]
	// A block can read the values of the blocks above it.
	const references = steps.slice(0, Math.max(index, 0)).flatMap((previous) => (capabilityOf(previous)?.outputs ?? []).map((output) => `{{ ${previous.key}.${output.key} }}`))
	const settings = step?.typeKey ? (
		<StepFields
			key={step.key}
			title={t(index ? 'reaction' : 'action')}
			step={step}
			capabilities={typesOf(step)}
			references={references}
			onChange={(next) => change((current) => index ? { ...current, reactions: current.reactions.map((item) => item.key === next.key ? next : item) } : { ...current, action: next })}
		/>
	) : undefined

	return (
		<main className="mx-auto max-w-6xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('builder')}</h1>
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
					onAdd={add}
					only={only}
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
