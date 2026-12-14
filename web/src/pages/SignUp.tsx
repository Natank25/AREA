/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignUp
*/

import { useI18n } from '@/lib/i18n'
import { Link, Navigate } from 'react-router'
import { LanguageSwitch } from '@/components/LanguageSwitch'
import { CredentialsForm } from '@/components/CredentialsForm'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useAuth } from '@/lib/auth-context'

export default function SignUp() {
	const { user, signUp } = useAuth()
	const { t } = useI18n()

	if (user) {
		return <Navigate to="/" replace />
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<div className="flex justify-end px-4"><LanguageSwitch /></div>
				<CardHeader>
					<CardTitle>{t('signUp')}</CardTitle>
					<CardDescription>{t('signUpHelp')}</CardDescription>
				</CardHeader>
				<CardContent>
					<CredentialsForm submitLabel={t('signUp')} newPassword onSubmit={signUp} />
					<p className="mt-4 text-sm text-muted-foreground">
						{t('hasAccount')} <Link to="/sign-in" className="underline">{t('signIn')}</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
