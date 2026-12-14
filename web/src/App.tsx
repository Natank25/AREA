/*
** EPITECH PROJECT, 2026
** Area
** File description:
** App
*/

import { Navigate, Route, Routes } from 'react-router'
import type { ReactNode } from 'react'
import { useAuth } from '@/auth/useAuth'
import OAuthDone from '@/pages/OAuthDone'
import SignIn from '@/pages/SignIn'
import SignUp from '@/pages/SignUp'
import WorkflowDemo from '@/pages/WorkflowDemo'

function RequireAuth({ children }: { children: ReactNode }) {
	const { token } = useAuth()
	return token ? children : <Navigate to="/sign-in" replace />
}

export default function App() {
	return (
		<Routes>
			<Route path="/sign-in" element={<SignIn />} />
			<Route path="/sign-up" element={<SignUp />} />
			<Route path="/oauth/done" element={<OAuthDone />} />
			<Route path="/workflows/demo" element={<RequireAuth><WorkflowDemo /></RequireAuth>} />
			<Route path="*" element={<Navigate to="/sign-in" replace />} />
		</Routes>
	)
}
