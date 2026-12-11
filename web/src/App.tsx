/*
** EPITECH PROJECT, 2026
** Area
** File description:
** App
*/

import { Navigate, Route, Routes } from 'react-router'
import SignIn from '@/pages/SignIn'
import SignUp from '@/pages/SignUp'
import WorkflowDemo from '@/pages/WorkflowDemo'

export default function App() {
	return (
		<Routes>
			<Route path="/sign-in" element={<SignIn />} />
			<Route path="/sign-up" element={<SignUp />} />
			<Route path="/workflows/demo" element={<WorkflowDemo />} />
			<Route path="*" element={<Navigate to="/sign-in" replace />} />
		</Routes>
	)
}
