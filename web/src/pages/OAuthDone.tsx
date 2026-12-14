import { useEffect, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useAuth } from '@/auth/useAuth'
import { apiRequest, ApiError } from '@/lib/api'

export default function OAuthDone() {
	const { token } = useAuth()
	const navigate = useNavigate()
	const [searchParams] = useSearchParams()
	const service = searchParams.get('service')
	const code = searchParams.get('code')
	const providerError = searchParams.get('error')
	const callbackError = providerError
		? providerError === 'access_denied'
			? 'Google authorization was cancelled.'
			: 'Google authorization could not be completed.'
		: !token
			? 'Your AREA session expired. Sign in again before connecting Google.'
			: service !== 'google' || !code
				? 'The Google authorization callback is invalid or expired.'
				: ''
	const [error, setError] = useState(callbackError)
	const started = useRef(false)

	useEffect(() => {
		if (started.current || callbackError || !token || !service || !code) return
		started.current = true

		void apiRequest(`/connections/${service}/exchange`, token, {
			method: 'POST',
			body: JSON.stringify({ code }),
		}).then(() => {
			navigate('/workflows/demo?google=connected', { replace: true })
		}).catch((cause: unknown) => {
			setError(cause instanceof ApiError
				? cause.message
				: 'Could not finish connecting Google. Please try again.')
		})
	}, [callbackError, code, navigate, service, token])

	return (
		<main className="mx-auto flex min-h-screen max-w-md items-center p-4">
			<div className="w-full rounded-xl border border-border bg-card p-6 text-card-foreground">
				<h1 className="text-xl font-semibold">Connect Google</h1>
				<p className="mt-2 text-sm text-muted-foreground" role={error ? 'alert' : undefined}>
					{error || 'Finishing Google connection…'}
				</p>
				{error && (
					<button className="mt-4 text-sm underline" onClick={() => navigate('/workflows/demo')}>
						Return to workflow
					</button>
				)}
			</div>
		</main>
	)
}
