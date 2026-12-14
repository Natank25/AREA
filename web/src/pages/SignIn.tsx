/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignIn
*/

import { useI18n } from '@/lib/i18n'
import { Link, Navigate } from 'react-router'
import { LanguageSwitch } from '@/components/LanguageSwitch'
import { CredentialsForm } from '@/components/CredentialsForm'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useAuth } from '@/lib/auth-context'

export default function SignIn() {
	const { user, signIn } = useAuth()
	const { t } = useI18n()

	if (user) {
		return <Navigate to="/" replace />
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<div className="flex justify-end px-4"><LanguageSwitch /></div>
				<CardHeader>
					<CardTitle>{t('signIn')}</CardTitle>
					<CardDescription>{t('signInHelp')}</CardDescription>
				</CardHeader>
				<CardContent>
					<CredentialsForm submitLabel={t('signIn')} onSubmit={signIn} />
					<p className="mt-4 text-sm text-muted-foreground">
						{t('noAccount')} <Link to="/sign-up" className="underline">{t('signUp')}</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
