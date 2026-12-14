/*
** EPITECH PROJECT, 2026
** Area
** File description:
** ProtectedRoute
*/

import { useI18n } from '@/lib/i18n'
import { Navigate, Outlet } from 'react-router'
import { AppHeader } from '@/components/AppHeader'
import { useAuth } from '@/lib/auth-context'

// Only a signed-in user sees these pages. The server also checks each request.
export function ProtectedRoute() {
	const { t } = useI18n()
	const { user } = useAuth()

	if (user === undefined) {
		return <p className="p-4" role="status">{t('loading')}</p>
	}
	return user ? <><AppHeader /><Outlet /></> : <Navigate to="/sign-in" replace />
}
