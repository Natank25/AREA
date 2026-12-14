/*
** EPITECH PROJECT, 2026
** Area
** File description:
** AppHeader
*/

import { NavLink } from 'react-router'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/lib/auth-context'

const links = [
	{ to: '/', label: 'Workflows' },
	{ to: '/workflows/new', label: 'New Workflow' },
	{ to: '/services', label: 'Services' },
	{ to: '/notifications', label: 'Notifications' },
]

export function AppHeader() {
	const { user, signOut } = useAuth()

	return (
		<header className="mx-auto flex max-w-2xl flex-wrap items-center gap-4 p-4">
			<nav aria-label="Main" className="flex flex-wrap gap-4">
				{links.map((link) => (
					<NavLink key={link.to} to={link.to} end className={({ isActive }) => isActive ? 'font-semibold underline' : 'hover:underline'}>
						{link.label}
					</NavLink>
				))}
			</nav>
			<span className="ml-auto text-sm text-muted-foreground">{user?.username}</span>
			<Button variant="outline" onClick={() => void signOut()}>Sign out</Button>
		</header>
	)
}
