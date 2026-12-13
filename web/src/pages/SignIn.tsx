/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignIn
*/

import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

export default function SignIn() {
	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<CardHeader>
					<CardTitle>Sign in</CardTitle>
					<CardDescription>Use your username and password.</CardDescription>
				</CardHeader>
				<CardContent>
					<form className="flex flex-col gap-4" onSubmit={(e) => e.preventDefault()}>
						<div className="flex flex-col gap-2">
							<Label htmlFor="username">Username</Label>
							<Input id="username" name="username" autoComplete="username" required />
						</div>
						<div className="flex flex-col gap-2">
							<Label htmlFor="password">Password</Label>
							<Input id="password" name="password" type="password" autoComplete="current-password" required />
						</div>
						<Button type="submit">Sign in</Button>
					</form>
					<p className="mt-4 text-sm text-muted-foreground">
						No account? <Link to="/sign-up" className="underline">Sign up</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
