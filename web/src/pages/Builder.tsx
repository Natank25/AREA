/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Builder
*/

import { Background, Controls, ReactFlow, type Node } from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { BlockPanel } from '@/components/BlockPanel'
import { useI18n } from '@/lib/i18n'

export default function Builder() {
	const { t } = useI18n()
	// A Workflow always starts with one Action.
	const nodes: Node[] = [{ id: 'action', position: { x: 0, y: 0 }, data: { label: t('action') } }]

	return (
		<main className="mx-auto max-w-6xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('builder')}</h1>
			<div className="flex h-[70vh] overflow-hidden rounded-lg border border-border">
				{/* React Flow fills its parent. The parent must have a size. */}
				<div className="min-w-0 flex-1">
					<ReactFlow nodes={nodes} fitView fitViewOptions={{ maxZoom: 1 }}>
						<Background />
						<Controls showInteractive={false} />
					</ReactFlow>
				</div>
				<BlockPanel />
			</div>
		</main>
	)
}
