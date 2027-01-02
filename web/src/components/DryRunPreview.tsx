/*
** EPITECH PROJECT, 2026
** Area
** File description:
** DryRunPreview
*/

import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { useI18n } from '@/lib/i18n'
import type { Step } from '@/lib/workflow'

type Props = {
	step: Step
}

// Asks the server what this block would send, and shows it. The server sends nothing.
// Shown only for the types that the catalogue marks with dryRun.
export function DryRunPreview({ step }: Props) {
	const { t } = useI18n()
	const [request, setRequest] = useState<unknown>()
	const [error, setError] = useState('')
	const [pending, setPending] = useState(false)

	async function preview() {
		setPending(true)
		setError('')
		try {
			const answer = await api<{ request: unknown }>(`/reactions/${encodeURIComponent(step.typeKey)}/dry-run`, {
				method: 'POST',
				body: { config: step.config },
			})
			setRequest(answer.request)
		} catch (failure) {
			setRequest(undefined)
			setError(failure instanceof Error ? failure.message : String(failure))
		} finally {
			setPending(false)
		}
	}

	return (
		<div className="mt-3">
			<Button type="button" variant="secondary" disabled={pending} onClick={preview}>{t('dryRun')}</Button>
			<p className="text-sm text-muted-foreground">{t('dryRunHint')}</p>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{request !== undefined && (
				<figure className="mt-2">
					<figcaption className="text-sm font-medium">{t('dryRunResult')}</figcaption>
					<pre className="max-h-64 overflow-auto rounded bg-muted p-2 text-xs whitespace-pre-wrap break-words">{JSON.stringify(request, null, 2)}</pre>
				</figure>
			)}
		</div>
	)
}
