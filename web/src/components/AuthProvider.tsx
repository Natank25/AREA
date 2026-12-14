/*
** EPITECH PROJECT, 2026
** Area
** File description:
** AuthProvider
*/

import { useEffect, useState, type ReactNode } from 'react'
import { api, tokenStore } from '@/lib/api'
import { AuthContext, type User } from '@/lib/auth-context'

type Session = {
	accessToken: string
	user: User
}

export function AuthProvider({ children }: { children: ReactNode }) {
	const [user, setUser] = useState<User | null | undefined>(() => tokenStore.get() ? undefined : null)

	// When the page loads with a saved token, ask the server who the user is.
	useEffect(() => {
		if (tokenStore.get()) {
			api<User>('/me').then(setUser).catch(() => setUser(null))
		}
	}, [])

	async function signIn(username: string, password: string) {
		const session = await api<Session>('/auth/login', { method: 'POST', body: { username, password } })
		tokenStore.set(session.accessToken)
		setUser(session.user)
	}

	// The server creates the account but does not open a session, so we sign in after it.
	async function signUp(username: string, password: string) {
		await api('/auth/register', { method: 'POST', body: { username, password } })
		await signIn(username, password)
	}

	// The browser forgets the token even if the server cannot be reached.
	async function signOut() {
		try {
			await api('/auth/logout', { method: 'POST' })
		} finally {
			tokenStore.clear()
			setUser(null)
		}
	}

	return <AuthContext value={{ user, signIn, signUp, signOut }}>{children}</AuthContext>
}
