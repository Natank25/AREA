import { createContext } from 'react'

export type User = { id: string; username: string }
export type AuthContextValue = {
	token: string | null
	user: User | null
	login: (username: string, password: string) => Promise<void>
	register: (username: string, password: string) => Promise<void>
	logout: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
