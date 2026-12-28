/*
** EPITECH PROJECT, 2026
** Area
** File description:
** ConnectionControls
*/

import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { authorizationUrl, disconnect, type Connection } from '@/lib/connections'
import { useI18n } from '@/lib/i18n'

type Props = {
	service: string
	name: string
	// Undefined when the user never connected this Service.
	connection?: Connection
	// Reads the connections again after a change.
	onChange: () => void
}

// The state of one OAuth2 Service, and the button that changes it.
export function ConnectionControls({ service, name, connection, onChange }: Props) {
	const { t } = useI18n()
	const [pending, setPending] = useState(false)
	const [error, setError] = useState<string>()
	const active = connection?.status === 'active'
	// A connection that is not active (expired, revoked) must be made again.
	const state = !connection ? t('notConnected') : active ? t('connected') : t('connectAgain')

	// Opens the provider page. The provider then sends the user to the page /oauth/done.
	async function connect() {
		setPending(true)
		setError(undefined)
		try {
			window.location.assign(await authorizationUrl(service))
		} catch (failure) {
			setError((failure as Error).message)
			setPending(false)
		}
	}

	async function remove() {
		setPending(true)
		setError(undefined)
		try {
			await disconnect(service)
			onChange()
		} catch (failure) {
			setError((failure as Error).message)
		} finally {
			setPending(false)
		}
	}

	return (
		<div className="mt-3 flex flex-wrap items-center gap-3">
			<p className={active ? 'text-sm font-medium' : 'text-sm text-muted-foreground'}>{state}</p>
			{active ? (
				<Button variant="outline" size="sm" disabled={pending} aria-label={`${t('disconnect')}: ${name}`} onClick={() => void remove()}>
					{t('disconnect')}
				</Button>
			) : (
				<Button size="sm" disabled={pending} aria-label={`${t('connect')}: ${name}`} onClick={() => void connect()}>
					{t('connect')}
				</Button>
			)}
			{error && <p role="alert" className="w-full text-sm text-destructive">{error}</p>}
		</div>
	)
}
