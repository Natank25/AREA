/*
** EPITECH PROJECT, 2026
** Area
** File description:
** BlockNode
*/

import { Handle, Position, type Node, type NodeProps } from '@xyflow/react'
import { Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'

export type BlockData = {
	kind: string
	name: string
	// The text for a block with missing settings.
	warning?: string
	selected: boolean
	openLabel: string
	removeLabel: string
	onOpen: () => void
	// Without this function, the user cannot remove the block.
	onRemove?: () => void
}

export type BlockFlowNode = Node<BlockData, 'block'>
export type AddFlowNode = Node<{ label: string, onAdd: () => void }, 'add'>

// The classes "nodrag nopan": a click on a button does not move the canvas.
const clickable = 'nodrag nopan pointer-events-auto'

// How one block shows on the canvas. A click on the block opens its settings.
export function BlockNode({ data }: NodeProps<BlockFlowNode>) {
	return (
		<div className={`flex size-full items-center gap-2 rounded-lg border bg-card pr-2 text-card-foreground ${data.selected ? 'border-primary' : 'border-border'}`}>
			{/* A link starts and ends on a "Handle". They are invisible: the user does not draw the links. */}
			<Handle type="target" position={Position.Top} className="opacity-0" />
			<button type="button" className={`${clickable} h-full min-w-0 flex-1 cursor-pointer rounded-lg px-3 text-left`} aria-label={`${data.openLabel}: ${data.kind}, ${data.name}`} onClick={data.onOpen}>
				<span className="block text-xs uppercase tracking-wide text-muted-foreground">
					{data.kind}
					{data.warning && <span className="ml-2 text-destructive">{data.warning}</span>}
				</span>
				<span className="block truncate text-sm font-medium">{data.name}</span>
			</button>
			{data.onRemove && (
				<Button type="button" variant="ghost" size="icon-sm" className={clickable} aria-label={`${data.removeLabel}: ${data.name}`} onClick={data.onRemove}>
					<Trash2 aria-hidden="true" />
				</Button>
			)}
			<Handle type="source" position={Position.Bottom} className="opacity-0" />
		</div>
	)
}

// The "+" below the last block, as in Power Automate.
export function AddNode({ data }: NodeProps<AddFlowNode>) {
	return (
		<div className="flex size-full justify-center">
			<Handle type="target" position={Position.Top} className="opacity-0" />
			<Button type="button" variant="outline" size="icon" className={`${clickable} rounded-full`} aria-label={data.label} title={data.label} onClick={data.onAdd}>
				<Plus aria-hidden="true" />
			</Button>
		</div>
	)
}
