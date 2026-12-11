/*
** EPITECH PROJECT, 2026
** Area
** File description:
** WorkflowNode
*/

import type { LucideIcon } from 'lucide-react'

type NodeKind = 'Action' | 'Reaction' | 'Condition'

type WorkflowNodeProps = {
	kind: NodeKind
	title: string
	detail: string
	icon: LucideIcon
}

export function WorkflowNode({ kind, title, detail, icon: Icon }: WorkflowNodeProps) {
	return (
		<div className="flex w-full items-start gap-3 rounded-lg border border-border bg-card p-4 text-card-foreground">
			<Icon className="mt-1 size-5 shrink-0 text-primary" aria-hidden="true" />
			<div>
				<p className="text-xs uppercase tracking-wide text-muted-foreground">{kind}</p>
				<p className="font-medium">{title}</p>
				<p className="text-sm text-muted-foreground">{detail}</p>
			</div>
		</div>
	)
}

export function Connector() {
	return <div className="h-6 w-px bg-border" aria-hidden="true" />
}


export function BranchLines({ side }: { side: 'left' | 'right' }) {
	return (
		<>
			<div className="absolute left-1/2 top-0 hidden h-6 w-px bg-border sm:block" aria-hidden="true" />
			<div
				className={`absolute top-0 hidden h-px bg-border sm:block ${side === 'left' ? 'left-1/2 right-0' : 'left-0 right-1/2'}`}
				aria-hidden="true"
			/>
		</>
	)
}