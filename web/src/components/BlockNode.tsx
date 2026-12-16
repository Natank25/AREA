/*
** EPITECH PROJECT, 2026
** Area
** File description:
** BlockNode
*/

import { Handle, Position, type Node, type NodeProps } from '@xyflow/react'
import { Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'

export type BlockData = {
	kind: string
	name: string
	removeLabel: string
	// Without this function, the user cannot remove the block.
	onRemove?: () => void
}

export type BlockFlowNode = Node<BlockData, 'block'>

// How one block shows on the canvas.
export function BlockNode({ data }: NodeProps<BlockFlowNode>) {
	return (
		<div className="flex size-full items-center gap-2 rounded-lg border border-border bg-card px-3 text-card-foreground">
			{/* A link starts and ends on a "Handle". They are invisible: the user does not draw the links. */}
			<Handle type="target" position={Position.Top} className="opacity-0" />
			<div className="min-w-0 flex-1">
				<p className="text-xs uppercase tracking-wide text-muted-foreground">{data.kind}</p>
				<p className="truncate text-sm font-medium">{data.name}</p>
			</div>
			{data.onRemove && (
				// "nodrag nopan": a click on the button does not move the canvas.
				<Button type="button" variant="ghost" size="icon-sm" className="nodrag nopan pointer-events-auto" aria-label={`${data.removeLabel}: ${data.name}`} onClick={data.onRemove}>
					<Trash2 aria-hidden="true" />
				</Button>
			)}
			<Handle type="source" position={Position.Bottom} className="opacity-0" />
		</div>
	)
}
