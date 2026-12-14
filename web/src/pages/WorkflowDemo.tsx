import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useAuth } from '@/auth/useAuth'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { apiRequest, ApiError } from '@/lib/api'

const GMAIL_SEND_SCOPE = 'https://www.googleapis.com/auth/gmail.send'

type Connection = {
	serviceKey: string
	status: string
	scopes: string[]
}

type CreatedWorkflow = { id: string }

async function fetchGoogleConnection(token: string): Promise<Connection | null> {
	const result = await apiRequest<{ connections: Connection[] }>('/connections', token)
	return result.connections.find((item) => item.serviceKey === 'google') ?? null
}

export default function WorkflowDemo() {
	const { token, user, logout } = useAuth()
	const navigate = useNavigate()
	const [searchParams] = useSearchParams()
	const [connection, setConnection] = useState<Connection | null>(null)
	const [loading, setLoading] = useState(true)
	const [connecting, setConnecting] = useState(false)
	const [error, setError] = useState('')
	const [notice, setNotice] = useState(() => searchParams.get('google') === 'connected'
		? 'Google is connected. You can now configure and send an email.'
		: '')
	const [workflow, setWorkflow] = useState<CreatedWorkflow | null>(null)
	const [saving, setSaving] = useState(false)
	const [running, setRunning] = useState(false)

	useEffect(() => {
		if (!token) return
		let cancelled = false
		void fetchGoogleConnection(token).then((result) => {
			if (!cancelled) setConnection(result)
		}).catch((cause: unknown) => {
			if (!cancelled) {
				setError(cause instanceof ApiError ? cause.message : 'Could not load connected services.')
			}
		}).finally(() => {
			if (!cancelled) setLoading(false)
		})
		return () => { cancelled = true }
	}, [token])

	async function connectGoogle() {
		if (!token) return
		setConnecting(true)
		setError('')
		try {
			const redirectUri = `${window.location.origin}/oauth/done`
			const result = await apiRequest<{ authorizationUrl: string }>(
				`/connections/google/authorize?redirectUri=${encodeURIComponent(redirectUri)}`,
				token,
			)
			window.location.assign(result.authorizationUrl)
		} catch (cause) {
			setConnecting(false)
			setError(cause instanceof ApiError
				? cause.message
				: 'Could not start Google authorization. Check the server OAuth setup.')
		}
	}

	async function disconnectGoogle() {
		if (!token) return
		setError('')
		try {
			await apiRequest('/connections/google', token, { method: 'DELETE' })
			setConnection(null)
			setWorkflow(null)
			setNotice('Google has been disconnected.')
		} catch (cause) {
			setError(cause instanceof ApiError ? cause.message : 'Could not disconnect Google.')
		}
	}

	async function saveWorkflow(event: React.FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (!token) return
		setSaving(true)
		setError('')
		setNotice('')
		const form = new FormData(event.currentTarget)
		const subject = String(form.get('subject')).trim()
		try {
			const created = await apiRequest<CreatedWorkflow>('/workflows', token, {
				method: 'POST',
				body: JSON.stringify({
					name: subject ? `Email: ${subject}` : 'Send an email',
					nodes: [
						{
							key: 'start',
							kind: 'action',
							typeKey: 'area.manual',
							config: {},
							nextNodeKey: 'sendEmail',
						},
						{
							key: 'sendEmail',
							kind: 'reaction',
							typeKey: 'google.send_mail',
							config: {
								to: String(form.get('to')).trim(),
								subject,
								body: String(form.get('body')),
							},
						},
					],
				}),
			})
			await apiRequest(`/workflows/${created.id}/enable`, token, { method: 'POST' })
			setWorkflow(created)
			setNotice('Workflow saved and enabled.')
		} catch (cause) {
			setError(cause instanceof ApiError ? cause.message : 'Could not save this workflow.')
		} finally {
			setSaving(false)
		}
	}

	async function runWorkflow() {
		if (!token || !workflow) return
		setRunning(true)
		setError('')
		try {
			await apiRequest(`/workflows/${workflow.id}/run`, token, {
				method: 'POST',
				body: JSON.stringify({}),
			})
			setNotice('Email workflow queued.')
		} catch (cause) {
			setError(cause instanceof ApiError ? cause.message : 'Could not run this workflow.')
		} finally {
			setRunning(false)
		}
	}

	async function signOut() {
		await logout()
		navigate('/sign-in', { replace: true })
	}

	const canSend = connection?.status === 'active' && connection.scopes.includes(GMAIL_SEND_SCOPE)

	return (
		<main className="mx-auto max-w-2xl space-y-6 p-4 sm:p-8">
			<header className="flex items-start justify-between gap-4">
				<div>
					<h1 className="text-2xl font-bold">Build a workflow</h1>
					<p className="mt-1 text-sm text-muted-foreground">
						Signed in as {user?.username}. Configure an email and send it from your Google account.
					</p>
				</div>
				<Button type="button" variant="outline" onClick={() => void signOut()}>Sign out</Button>
			</header>

			<section className="rounded-xl border border-border bg-card p-5 text-card-foreground">
				<div className="flex flex-wrap items-center justify-between gap-4">
					<div>
						<h2 className="font-semibold">Google connection</h2>
						<p className="mt-1 text-sm text-muted-foreground">
							{loading
								? 'Checking connection…'
								: canSend
									? 'Connected with permission to send email.'
									: connection
										? 'Reconnect Google and approve the Gmail send permission.'
										: 'Connect Google to authorize sending email.'}
						</p>
					</div>
					<div className="flex gap-2">
						<Button type="button" onClick={() => void connectGoogle()} disabled={connecting || loading}>
							{connecting ? 'Opening Google…' : canSend ? 'Reconnect Google' : 'Connect Google'}
						</Button>
						{connection && (
							<Button type="button" variant="outline" onClick={() => void disconnectGoogle()}>
								Disconnect
							</Button>
						)}
					</div>
				</div>
				<p className="mt-3 text-xs text-muted-foreground">
					AREA never asks for or stores your Google password. Sign in on Google’s authorization page.
				</p>
			</section>

			<section className="rounded-xl border border-border bg-card p-5 text-card-foreground">
				<h2 className="font-semibold">Send an email</h2>
				<p className="mt-1 text-sm text-muted-foreground">
					Add a manual start and a Google email action to your workflow.
				</p>
				<form className="mt-5 flex flex-col gap-4" onSubmit={saveWorkflow}>
					<div className="flex flex-col gap-2">
						<Label htmlFor="to">Recipient</Label>
						<Input id="to" name="to" type="email" placeholder="name@example.com" required />
					</div>
					<div className="flex flex-col gap-2">
						<Label htmlFor="subject">Subject</Label>
						<Input id="subject" name="subject" placeholder="Hello" required />
					</div>
					<div className="flex flex-col gap-2">
						<Label htmlFor="body">Message</Label>
						<textarea
							id="body"
							name="body"
							required
							rows={5}
							placeholder="Write your email…"
							className="w-full rounded-lg border border-input bg-background px-3 py-2 text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
						/>
					</div>

					{error && <p role="alert" className="text-sm text-destructive">{error}</p>}
					{notice && <p role="status" className="text-sm text-muted-foreground">{notice}</p>}
					<div className="flex flex-wrap gap-2">
						<Button type="submit" disabled={!canSend || saving}>
							{saving ? 'Saving…' : 'Save workflow'}
						</Button>
						{workflow && (
							<Button type="button" variant="outline" disabled={running} onClick={() => void runWorkflow()}>
								{running ? 'Queueing…' : 'Run now'}
							</Button>
						)}
					</div>
					{!canSend && !loading && (
						<p className="text-sm text-muted-foreground">
							Connect Google and grant Gmail send access before saving this workflow.
						</p>
					)}
				</form>
			</section>
		</main>
	)
}
