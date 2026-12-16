/*
** EPITECH PROJECT, 2026
** Area
** File description:
** AppHeader
*/

import { useI18n } from '@/lib/i18n'
import { NavLink } from 'react-router'
import { LanguageSwitch } from '@/components/LanguageSwitch'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/lib/auth-context'

const links = [
	{ to: '/', label: 'workflows' },
	{ to: '/workflows/new', label: 'newWorkflow' },
	{ to: '/workflows/builder', label: 'builder' },
	{ to: '/services', label: 'services' },
	{ to: '/notifications', label: 'notifications' },
] as const

export function AppHeader() {
	const { t } = useI18n()
	const { user, signOut } = useAuth()

	return (
		<header className="mx-auto flex max-w-4xl flex-wrap items-center gap-4 p-4">
			<nav aria-label={t('mainMenu')} className="flex flex-wrap gap-4">
				{links.map((link) => (
					<NavLink key={link.to} to={link.to} end className={({ isActive }) => isActive ? 'font-semibold underline' : 'hover:underline'}>
						{t(link.label)}
					</NavLink>
				))}
			</nav>
			{/* These items stay together. On a small screen, they move to the next line as one block. */}
			<div className="ml-auto flex items-center gap-4">
				<span className="text-sm text-muted-foreground">{user?.username}</span>
				<LanguageSwitch />
				<Button variant="outline" onClick={() => void signOut()}>{t('signOut')}</Button>
			</div>
		</header>
	)
}
