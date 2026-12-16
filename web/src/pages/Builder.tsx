/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Builder
*/

import { Background, Controls, ReactFlow, type Node, type ReactFlowInstance } from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { useEffect, useRef, useState, type DragEvent } from 'react'
import { BlockPanel } from '@/components/BlockPanel'
import { addBlock, BLOCK_DATA, type Block } from '@/lib/builder'
import { useCatalog } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'
import type { Draft } from '@/lib/workflow'

// A node with a fixed size shows immediately. React Flow does not have to measure it.
const NODE = { width: 220, height: 56 }
const GAP = 100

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
	const flow = useRef<ReactFlowInstance>(null)
	const lastReaction = useRef(0)

	const blocks = catalog?.services.flatMap((service) => [...service.actions, ...service.reactions]) ?? []
	const nameOf = (typeKey: string) => blocks.find((block) => block.key === typeKey)?.name
	const nodes: Node[] = [draft.action, ...draft.reactions].map((step, index) => ({
		id: step.key,
		position: { x: 0, y: index * GAP },
		data: { label: nameOf(step.typeKey) ? `${t(index ? 'reaction' : 'action')}: ${nameOf(step.typeKey)}` : t('action') },
		...NODE,
	}))

	// Show all the nodes again after the user adds one.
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
					<ReactFlow nodes={nodes} onInit={(instance) => { flow.current = instance }} fitView fitViewOptions={{ maxZoom: 1 }}>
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
