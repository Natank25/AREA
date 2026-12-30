/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Runs
*/

import { useI18n } from '@/lib/i18n'
import { useState } from 'react'
import { useParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { useLoad } from '@/lib/use-load'

type Status = 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED' | 'CANCELLED' | 'SKIPPED'
type Run = { id: string, status: Status, error: string | null, createdAt: string }
type RunStep = {
	nodeKey: string
	attempt: number
	status: Status
	output: Record<string, unknown> | null
	conditionResult: boolean | null
	error: string | null
}

// What each node of one Run did.
function Steps({ runId }: { runId: string }) {
	const { t } = useI18n()
	const { data, error } = useLoad<{ steps: RunStep[] }>(`/executions/${runId}`, 3000)

	return (
		<ol className="mt-2 text-sm">
			{error && <li role="alert" className="text-destructive">{error}</li>}
			{data?.steps.map((step) => (
				<li key={`${step.nodeKey}-${step.attempt}`} className="mt-1">
					<span className="font-semibold">{step.nodeKey}</span>: {t(step.status)}
					{step.conditionResult !== null && `, ${t(step.conditionResult ? 'conditionTrue' : 'conditionFalse')}`}
					{step.error && <span className="text-destructive">, {step.error}</span>}
					{step.output && <code className="block break-all text-muted-foreground">{JSON.stringify(step.output)}</code>}
					{typeof step.output?.preview_url === 'string' && (
						<div className="mt-2">
							<p>{String(step.output.artist ?? '')} — {String(step.output.title ?? '')}</p>
							<audio
								controls
								preload="none"
								className="mt-1 block max-w-full"
								src={step.output.preview_url}
								aria-label={t('playPreview')}
							/>
						</div>
					)}
				</li>
			))}
		</ol>
	)
}

export default function Runs() {
	const { t, language } = useI18n()
	const { workflowId } = useParams()
	const { data, error } = useLoad<{ executions: Run[] }>(`/workflows/${workflowId}/executions`, 3000)
	const [open, setOpen] = useState<string>()

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('runs')}</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{!data && !error && <p>{t('loading')}</p>}
			{data?.executions.length === 0 && <p>{t('noRun')}</p>}
			<ul>
				{data?.executions.map((run) => (
					<li key={run.id} className="mb-3 rounded-lg border p-3">
						<p>{new Date(run.createdAt).toLocaleString(language)}: {t(run.status)}</p>
						{run.error && <p className="text-destructive">{run.error}</p>}
						<Button variant="outline" className="mt-2" aria-expanded={open === run.id} onClick={() => setOpen(open === run.id ? undefined : run.id)}>
							{t(open === run.id ? 'hideSteps' : 'showSteps')}
						</Button>
						{open === run.id && <Steps runId={run.id} />}
					</li>
				))}
			</ul>
		</main>
	)
}
