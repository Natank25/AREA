/*
** EPITECH PROJECT, 2026
** Area
** File description:
** api
*/

import { getLanguage, translate } from './i18n'

// All server routes start with this prefix.
// The browser sends each request to the address of the web client. Then a proxy sends it to the server:
// - with "npm run dev" (development), the Vite proxy does this. See vite.config.ts.
// - with "docker compose up" (final product), Traefik does this. See infra/traefik/dynamic.yml.
const BASE_URL = '/api/v1'
const TOKEN_KEY = 'area.token'

export const tokenStore = {
	get: () => localStorage.getItem(TOKEN_KEY),
	set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
	clear: () => localStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
	status: number

	constructor(status: number, message: string) {
		super(message)
		this.name = 'ApiError'
		this.status = status
	}
}

// The server sends errors in this format. It is the "Problem Details" standard (RFC 9457).
type Problem = {
	detail?: string
	title?: string
	errors?: { field: string, message: string }[]
}

// The message that the user sees. The field errors come first, then the detail, then the status.
function problemMessage(status: number, problem: Problem | null): string {
	if (problem?.errors?.length) {
		return problem.errors.map((error) => `${error.field}: ${error.message}`).join(', ')
	}
	return problem?.detail ?? problem?.title ?? `${translate('requestFailed')} (${status})`
}

// Sends one request to the server, with the saved token. A refused request throws an ApiError.
export async function api<T>(path: string, options: { method?: string, body?: unknown } = {}): Promise<T> {
	// The server writes its errors in the language that the user chose in the app, not the language of the browser.
	const headers = new Headers({ Accept: 'application/json', 'Accept-Language': getLanguage() })
	const token = tokenStore.get()

	if (token) {
		headers.set('Authorization', `Bearer ${token}`)
	}
	if (options.body !== undefined) {
		headers.set('Content-Type', 'application/json')
	}

	const response = await fetch(`${BASE_URL}${path}`, {
		method: options.method ?? 'GET',
		headers,
		body: options.body === undefined ? undefined : JSON.stringify(options.body),
	}).catch(() => {
		throw new ApiError(0, translate('unreachable'))
	})

	// The server refuses the saved token. Delete it and open the sign in page.
	if (response.status === 401 && token && !path.startsWith('/auth/')) {
		tokenStore.clear()
		window.location.assign('/sign-in')
	}
	if (!response.ok) {
		const problem = await response.json().catch(() => null) as Problem | null
		throw new ApiError(response.status, problemMessage(response.status, problem))
	}
	if (response.status === 204) {
		return undefined as T
	}
	return await response.json() as T
}
