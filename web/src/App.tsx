/*
** EPITECH PROJECT, 2026
** Area
** File description:
** App
*/

import { Navigate, Route, Routes } from 'react-router'
import { ProtectedRoute } from '@/components/ProtectedRoute'
import Builder from '@/pages/Builder'
import Catalog from '@/pages/Catalog'
import Home from '@/pages/Home'
import Notifications from '@/pages/Notifications'
import OAuthDone from '@/pages/OAuthDone'
import Runs from '@/pages/Runs'
import SignIn from '@/pages/SignIn'
import SignUp from '@/pages/SignUp'

export default function App() {
	return (
		<Routes>
			<Route path="/sign-in" element={<SignIn />} />
			<Route path="/sign-up" element={<SignUp />} />
			<Route element={<ProtectedRoute />}>
				<Route path="/" element={<Home />} />
				<Route path="/services" element={<Catalog />} />
				<Route path="/workflows/new" element={<Builder />} />
				{/* The old address of the builder. */}
				<Route path="/workflows/builder" element={<Navigate to="/workflows/new" replace />} />
				<Route path="/workflows/:workflowId" element={<Runs />} />
				<Route path="/notifications" element={<Notifications />} />
				<Route path="/oauth/done" element={<OAuthDone />} />
			</Route>
			<Route path="*" element={<Navigate to="/" replace />} />
		</Routes>
	)
}
