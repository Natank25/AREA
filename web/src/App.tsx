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
import NewWorkflow from '@/pages/NewWorkflow'
import Notifications from '@/pages/Notifications'
import Runs from '@/pages/Runs'
import SignIn from '@/pages/SignIn'
import SignUp from '@/pages/SignUp'
import WorkflowDemo from '@/pages/WorkflowDemo'

export default function App() {
	return (
		<Routes>
			<Route path="/sign-in" element={<SignIn />} />
			<Route path="/sign-up" element={<SignUp />} />
			<Route element={<ProtectedRoute />}>
				<Route path="/" element={<Home />} />
				<Route path="/services" element={<Catalog />} />
				<Route path="/workflows/new" element={<NewWorkflow />} />
				<Route path="/workflows/builder" element={<Builder />} />
				<Route path="/workflows/:workflowId" element={<Runs />} />
				<Route path="/notifications" element={<Notifications />} />
				<Route path="/workflows/demo" element={<WorkflowDemo />} />
			</Route>
			<Route path="*" element={<Navigate to="/" replace />} />
		</Routes>
	)
}
