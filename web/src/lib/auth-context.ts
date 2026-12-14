/*
** EPITECH PROJECT, 2026
** Area
** File description:
** auth-context
*/

import { createContext, useContext } from 'react'

export type User = {
	id: string
	username: string
}

export type Auth = {
	// undefined: we do not know yet. null: nobody is signed in.
	user: User | null | undefined
	signIn: (username: string, password: string) => Promise<void>
	signUp: (username: string, password: string) => Promise<void>
	signOut: () => Promise<void>
}

export const AuthContext = createContext<Auth | null>(null)

export function useAuth(): Auth {
	const auth = useContext(AuthContext)
	if (!auth) {
		throw new Error('useAuth must be used inside AuthProvider')
	}
	return auth
}
