/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignUp
*/

import { Link, Navigate } from 'react-router'
import { CredentialsForm } from '@/components/CredentialsForm'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useAuth } from '@/lib/auth-context'

export default function SignUp() {
	const { user, signUp } = useAuth()

	if (user) {
		return <Navigate to="/" replace />
	}

	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<CardHeader>
					<CardTitle>Sign up</CardTitle>
					<CardDescription>Create your account.</CardDescription>
				</CardHeader>
				<CardContent>
					<CredentialsForm submitLabel="Sign up" newPassword onSubmit={signUp} />
					<p className="mt-4 text-sm text-muted-foreground">
						Already have an account? <Link to="/sign-in" className="underline">Sign in</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
