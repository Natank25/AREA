/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Runs
*/

import { useState } from 'react'
import { useParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { useLoad } from '@/lib/use-load'

type Run = { id: string, status: string, error: string | null, createdAt: string }
type RunStep = {
	nodeKey: string
	attempt: number
	status: string
	output: Record<string, unknown> | null
	conditionResult: boolean | null
	error: string | null
}

// What each node of one Run did.
function Steps({ runId }: { runId: string }) {
	const { data, error } = useLoad<{ steps: RunStep[] }>(`/executions/${runId}`, 3000)

	return (
		<ol className="mt-2 text-sm">
			{error && <li role="alert" className="text-destructive">{error}</li>}
			{data?.steps.map((step) => (
				<li key={`${step.nodeKey}-${step.attempt}`} className="mt-1">
					<span className="font-semibold">{step.nodeKey}</span>: {step.status.toLowerCase()}
					{step.conditionResult !== null && `, condition ${step.conditionResult ? 'true' : 'false'}`}
					{step.error && <span className="text-destructive">, {step.error}</span>}
					{step.output && <code className="block break-all text-muted-foreground">{JSON.stringify(step.output)}</code>}
				</li>
			))}
		</ol>
	)
}

export default function Runs() {
	const { workflowId } = useParams()
	const { data, error } = useLoad<{ executions: Run[] }>(`/workflows/${workflowId}/executions`, 3000)
	const [open, setOpen] = useState<string>()

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">Runs</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{!data && !error && <p>Loading...</p>}
			{data?.executions.length === 0 && <p>No Run yet.</p>}
			<ul>
				{data?.executions.map((run) => (
					<li key={run.id} className="mb-3 rounded-lg border p-3">
						<p>{new Date(run.createdAt).toLocaleString()}: {run.status.toLowerCase()}</p>
						{run.error && <p className="text-destructive">{run.error}</p>}
						<Button variant="outline" className="mt-2" aria-expanded={open === run.id} onClick={() => setOpen(open === run.id ? undefined : run.id)}>
							{open === run.id ? 'Hide steps' : 'Show steps'}
						</Button>
						{open === run.id && <Steps runId={run.id} />}
					</li>
				))}
			</ul>
		</main>
	)
}
