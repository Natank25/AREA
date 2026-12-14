import { useState } from 'react'
import type { ReactNode } from 'react'
import { apiRequest } from '@/lib/api'
import { AuthContext, type User } from '@/auth/auth-context'

const TOKEN_KEY = 'area.access-token'
const USER_KEY = 'area.user'
function storedUser(): User | null {
	try {
		const value = sessionStorage.getItem(USER_KEY)
		return value ? JSON.parse(value) as User : null
	} catch {
		return null
	}
}

export function AuthProvider({ children }: { children: ReactNode }) {
	const [token, setToken] = useState(() => sessionStorage.getItem(TOKEN_KEY))
	const [user, setUser] = useState<User | null>(storedUser)

	async function login(username: string, password: string) {
		const result = await apiRequest<{ accessToken: string; user: User }>('/auth/login', undefined, {
			method: 'POST',
			body: JSON.stringify({ username, password }),
		})
		sessionStorage.setItem(TOKEN_KEY, result.accessToken)
		sessionStorage.setItem(USER_KEY, JSON.stringify(result.user))
		setToken(result.accessToken)
		setUser(result.user)
	}

	async function register(username: string, password: string) {
		await apiRequest('/auth/register', undefined, {
			method: 'POST',
			body: JSON.stringify({ username, password }),
		})
		await login(username, password)
	}

	async function logout() {
		try {
			if (token) {
				await apiRequest('/auth/logout', token, { method: 'POST' })
			}
		} finally {
			sessionStorage.removeItem(TOKEN_KEY)
			sessionStorage.removeItem(USER_KEY)
			setToken(null)
			setUser(null)
		}
	}

	return <AuthContext.Provider value={{ token, user, login, register, logout }}>{children}</AuthContext.Provider>
}
