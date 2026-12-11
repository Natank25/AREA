/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SignUp
*/

import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

export default function SignUp() {
	return (
		<main className="mx-auto flex min-h-screen max-w-sm items-center p-4">
			<Card className="w-full">
				<CardHeader>
					<CardTitle>Sign up</CardTitle>
					<CardDescription>Create your account.</CardDescription>
				</CardHeader>
				<CardContent>
					<form className="flex flex-col gap-4" onSubmit={(e) => e.preventDefault()}>
						<div className="flex flex-col gap-2">
							<Label htmlFor="username">Username</Label>
							<Input id="username" name="username" autoComplete="username" required />
						</div>
						<div className="flex flex-col gap-2">
							<Label htmlFor="email">Email</Label>
							<Input id="email" name="email" type="email" autoComplete="email" required />
						</div>
						<div className="flex flex-col gap-2">
							<Label htmlFor="password">Password</Label>
							<Input id="password" name="password" type="password" autoComplete="new-password" required />
						</div>
						<Button type="submit">Sign up</Button>
					</form>
					<p className="mt-4 text-sm text-muted-foreground">
						Already have an account? <Link to="/sign-in" className="underline">Sign in</Link>
					</p>
				</CardContent>
			</Card>
		</main>
	)
}
