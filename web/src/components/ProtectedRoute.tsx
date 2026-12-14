/*
** EPITECH PROJECT, 2026
** Area
** File description:
** ProtectedRoute
*/

import { Navigate, Outlet } from 'react-router'
import { AppHeader } from '@/components/AppHeader'
import { useAuth } from '@/lib/auth-context'

// Shows its pages to a signed-in user only. This is for comfort: the server checks each request itself.
export function ProtectedRoute() {
	const { user } = useAuth()

	if (user === undefined) {
		return <p className="p-4" role="status">Loading...</p>
	}
	return user ? <><AppHeader /><Outlet /></> : <Navigate to="/sign-in" replace />
}
