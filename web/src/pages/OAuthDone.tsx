/*
** EPITECH PROJECT, 2026
** Area
** File description:
** OAuthDone
*/

import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { useCatalog } from '@/lib/catalog'
import { finishConnection, readCallback } from '@/lib/connections'
import { useI18n, type TextKey } from '@/lib/i18n'

// The error codes that the server can send after the provider page.
const ERRORS: Record<string, TextKey> = {
	access_denied: 'connectionRefused',
	invalid_request: 'connectionFailed',
}

// The provider sends the user back to this page. The page attaches the Service with the one-time code.
export default function OAuthDone() {
	const { t } = useI18n()
	const { catalog } = useCatalog()
	const [callback] = useState(() => readCallback(window.location.search))
	const [result, setResult] = useState<{ ok: boolean, text: string }>()
	// The code works one time only. React can run the effect two times in development.
	const sent = useRef(false)

	useEffect(() => {
		if (!callback || 'error' in callback || sent.current)
			return
		sent.current = true
		finishConnection(callback.service, callback.code)
			.then(() => setResult({ ok: true, text: t('connectionDone') }))
			.catch((failure: Error) => setResult({ ok: false, text: failure.message }))
	}, [callback, t])

	// The provider refused, or the user refused: there is no code to send.
	const refused = callback && 'error' in callback ? t(ERRORS[callback.error] ?? 'connectionFailed') : undefined

	const name = catalog?.services.find((service) => service.key === callback?.service)?.name ?? callback?.service

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{name ? `${t('connection')}: ${name}` : t('connection')}</h1>
			{!callback && <p role="alert" className="text-destructive">{t('connectionFailed')}</p>}
			{refused && <p role="alert" className="text-destructive">{refused}</p>}
			{callback && !refused && !result && <p>{t('loading')}</p>}
			{result && <p role={result.ok ? 'status' : 'alert'} className={result.ok ? '' : 'text-destructive'}>{result.text}</p>}
			<Link to="/services" className="mt-4 inline-block underline">{t('backToServices')}</Link>
		</main>
	)
}
