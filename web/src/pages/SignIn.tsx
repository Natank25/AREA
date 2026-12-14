/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignIn
*/

import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '@/lib/api'
import { useAuth } from '@/auth/useAuth'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

export default function SignIn() {
	const { login } = useAuth()
	const navigate = useNavigate()
	const [error, setError] = useState('')
	const [busy, setBusy] = useState(false)

	async function submit(event: React.FormEvent<HTMLFormElement>) {
		event.preventDefault()
		setError('')
		setBusy(true)
		const form = new FormData(event.currentTarget)
		try {
			await login(String(form.get('username')), String(form.get('password')))
			navigate('/workflows/demo')
		} catch (cause) {
			setError(cause instanceof ApiError ? cause.message : 'Unable to sign in. Please try again.')
		} finally {
			setBusy(false)
		}
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<CardHeader>
					<CardTitle>Sign in</CardTitle>
					<CardDescription>Use your username and password.</CardDescription>
				</CardHeader>
				<CardContent>
					<form className="flex flex-col gap-4" onSubmit={submit}>
						<div className="flex flex-col gap-2">
							<Label htmlFor="username">Username</Label>
							<Input
								id="username"
								name="username"
								autoComplete="username"
								minLength={3}
								maxLength={32}
								pattern="[A-Za-z0-9_.-]{3,32}"
								title="Use 3–32 letters, numbers, dots, underscores or hyphens."
								required
							/>
						</div>
						<div className="flex flex-col gap-2">
							<Label htmlFor="password">Password</Label>
							<Input
								id="password"
								name="password"
								type="password"
								autoComplete="current-password"
								minLength={8}
								maxLength={72}
								required
							/>
						</div>
						{error && <p role="alert" className="text-sm text-destructive">{error}</p>}
						<Button type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</Button>
					</form>
					<p className="mt-4 text-sm text-muted-foreground">
						No account? <Link to="/sign-up" className="underline">Sign up</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
