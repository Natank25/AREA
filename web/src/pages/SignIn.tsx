/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignIn
*/

import { Link, Navigate } from 'react-router'
import { CredentialsForm } from '@/components/CredentialsForm'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useAuth } from '@/lib/auth-context'

export default function SignIn() {
	const { user, signIn } = useAuth()

	if (user) {
		return <Navigate to="/" replace />
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<CardHeader>
					<CardTitle>Sign in</CardTitle>
					<CardDescription>Use your username and password.</CardDescription>
				</CardHeader>
				<CardContent>
					<CredentialsForm submitLabel="Sign in" onSubmit={signIn} />
					<p className="mt-4 text-sm text-muted-foreground">
						No account? <Link to="/sign-up" className="underline">Sign up</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
