/*
** EPITECH PROJECT, 2026
** Area
** File description:
** App
*/

import { Navigate, Route, Routes } from 'react-router'
import SignIn from '@/pages/SignIn'
import SignUp from '@/pages/SignUp'

export default function App() {
	return (
		<Routes>
			<Route path="/sign-in" element={<SignIn />} />
			<Route path="/sign-up" element={<SignUp />} />
			<Route path="*" element={<Navigate to="/sign-in" replace />} />
		</Routes>
	)
}
