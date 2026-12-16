/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Builder
*/

import { Background, Controls, ReactFlow, type Edge, type ReactFlowInstance } from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { useEffect, useRef, useState, type DragEvent } from 'react'
import { BlockNode, type BlockFlowNode } from '@/components/BlockNode'
import { BlockPanel } from '@/components/BlockPanel'
import { addBlock, BLOCK_DATA, removeBlock, type Block } from '@/lib/builder'
import { useCatalog } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'
import type { Draft } from '@/lib/workflow'

// A node with a fixed size shows immediately. React Flow does not have to measure it.
const NODE = { width: 220, height: 56 }
const GAP = 100

// Define this outside of the component: React Flow needs the same object each time.
const nodeTypes = { block: BlockNode }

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
	const [added, setAdded] = useState('')
	const flow = useRef<ReactFlowInstance<BlockFlowNode>>(null)
	const lastReaction = useRef(0)

	const blocks = catalog?.services.flatMap((service) => [...service.actions, ...service.reactions]) ?? []
	const nameOf = (typeKey: string) => blocks.find((block) => block.key === typeKey)?.name
	const steps = [draft.action, ...draft.reactions]
	const nodes: BlockFlowNode[] = steps.map((step, index) => ({
		id: step.key,
		type: 'block',
		position: { x: 0, y: index * GAP },
		data: {
			kind: t(index ? 'reaction' : 'action'),
			name: nameOf(step.typeKey) ?? t('chooseBlock'),
			removeLabel: t('remove'),
			onRemove: step.typeKey ? () => setDraft((current) => removeBlock(current, step.key)) : undefined,
		},
		...NODE,
	}))
	// Each block links to the block below it.
	const edges: Edge[] = steps.slice(1).map((step, index) => ({ id: step.key, source: steps[index].key, target: step.key }))

	// Show all the nodes again when their number changes.
	useEffect(() => {
		void flow.current?.fitView({ maxZoom: 1 })
	}, [nodes.length])

	function add(block: Block) {
		const key = block.kind === 'reaction' ? `reaction_${++lastReaction.current}` : 'action'
		setDraft((current) => addBlock(current, block, key))
		setAdded(nameOf(block.typeKey) ?? '')
	}

	function drop(event: DragEvent) {
		// Only a block can drop here: see "onDragOver".
		const data = event.dataTransfer.getData(BLOCK_DATA)
		if (!data)
			return
		event.preventDefault()
		add(JSON.parse(data) as Block)
	}

	return (
		<main className="mx-auto max-w-6xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('builder')}</h1>
			<div className="flex h-[70vh] overflow-hidden rounded-lg border border-border">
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
				<BlockPanel catalog={catalog} error={error} onAdd={add} />
			</div>
			{/* A screen reader reads this text after each new block. */}
			<p role="status" className="sr-only">{added && `${t('added')}: ${added}`}</p>
		</main>
	)
}
