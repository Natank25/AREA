/*
** EPITECH PROJECT, 2026
** Area
** File description:
** CredentialsForm
*/

import { useI18n } from '@/lib/i18n'
import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

type CredentialsFormProps = {
	submitLabel: string
	newPassword?: boolean
	onSubmit: (username: string, password: string) => Promise<void>
}

// The form of the sign in and sign up pages.
export function CredentialsForm({ submitLabel, newPassword = false, onSubmit }: CredentialsFormProps) {
	const { t } = useI18n()
	const [error, setError] = useState<string | null>(null)
	const [pending, setPending] = useState(false)

	async function handleSubmit(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		const data = new FormData(event.currentTarget)
		setError(null)
		setPending(true)
		try {
			await onSubmit(String(data.get('username')), String(data.get('password')))
		} catch (failure) {
			setError(failure instanceof Error ? failure.message : t('unknownError'))
		} finally {
			setPending(false)
		}
	}

	// These field rules come from the server. The server checks them again.
	return (
		<form className="flex flex-col gap-4" onSubmit={handleSubmit}>
			<div className="flex flex-col gap-2">
				<Label htmlFor="username">{t('username')}</Label>
				<Input
					id="username"
					name="username"
					autoComplete="username"
					pattern="[A-Za-z0-9_.\-]{3,32}"
					title={t('usernameRule')}
					required
				/>
			</div>
			<div className="flex flex-col gap-2">
				<Label htmlFor="password">{t('password')}</Label>
				<Input
					id="password"
					name="password"
					type="password"
					autoComplete={newPassword ? 'new-password' : 'current-password'}
					minLength={newPassword ? 8 : undefined}
					maxLength={72}
					required
				/>
			</div>
			{error && <p className="text-sm text-destructive" role="alert">{error}</p>}
			<Button type="submit" disabled={pending}>{submitLabel}</Button>
		</form>
	)
}
