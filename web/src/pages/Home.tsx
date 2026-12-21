/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Home
*/

import { useI18n } from '@/lib/i18n'
import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { api } from '@/lib/api'
import { useLoad } from '@/lib/use-load'

type Workflow = { id: string, name: string, enabled: boolean }

export default function Home() {
	const { t } = useI18n()
	const { data, error, reload } = useLoad<{ workflows: Workflow[] }>('/workflows')
	// The answer to the last button, for one Workflow.
	const [message, setMessage] = useState<{ id: string, text: string }>()

	// Enables, disables or runs one Workflow, then reads the list again.
	async function send(workflow: Workflow, command: 'enable' | 'disable' | 'run') {
		setMessage(undefined)
		try {
			await api(`/workflows/${workflow.id}/${command}`, { method: 'POST' })
			if (command === 'run')
				setMessage({ id: workflow.id, text: t('runStarted') })
			reload()
		} catch (failure) {
			setMessage({ id: workflow.id, text: (failure as Error).message })
		}
	}

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('workflows')}</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{!data && !error && <p>{t('loading')}</p>}
			{data?.workflows.length === 0 && <p>{t('noWorkflow')} <Link to="/workflows/new" className="underline">{t('createOne')}</Link></p>}
			{data?.workflows.map((workflow) => (
				<Card key={workflow.id} className="mb-4">
					<CardHeader>
						<CardTitle><h2>{workflow.name}</h2></CardTitle>
						<CardDescription>{t(workflow.enabled ? 'enabled' : 'disabled')}</CardDescription>
					</CardHeader>
					<CardContent className="flex flex-wrap items-center gap-3">
						<Button onClick={() => void send(workflow, workflow.enabled ? 'disable' : 'enable')}>
							{t(workflow.enabled ? 'disable' : 'enable')}
						</Button>
						<Button variant="outline" onClick={() => void send(workflow, 'run')}>{t('runNow')}</Button>
						<Link to={`/workflows/${workflow.id}`} className="underline">{t('runs')}</Link>
						{message?.id === workflow.id && <p role="status" className="w-full">{message.text}</p>}
					</CardContent>
				</Card>
			))}
		</main>
	)
}
