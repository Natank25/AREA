/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Home
*/

import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/lib/auth-context'

export default function Home() {
	const { user, signOut } = useAuth()

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="text-2xl font-bold">AREA</h1>
			<p className="mb-4 text-muted-foreground">Signed in as {user?.username}.</p>
			<p className="mb-2">
				<Link to="/services" className="underline">Services</Link>
			</p>
			<p className="mb-2">
				<Link to="/workflows/new" className="underline">New Workflow</Link>
			</p>
			<p className="mb-6">
				<Link to="/workflows/demo" className="underline">Demo workflow</Link>
			</p>
			<Button variant="outline" onClick={() => void signOut()}>Sign out</Button>
		</main>
	)
}
