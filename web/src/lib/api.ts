/*
** EPITECH PROJECT, 2026
** Area
** File description:
** api
*/

// Every route of the server is under this prefix.
// The browser calls it on the origin of the web client, then a proxy forwards it to the server:
// - with "npm run dev" (development), the proxy of Vite does it, see vite.config.ts;
// - with "docker compose up" (delivered product), Traefik does it, see infra/traefik/dynamic.yml.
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

// Format of the errors sent by the server. It follows the "Problem Details" standard (RFC 9457).
type Problem = {
	detail?: string
	title?: string
	errors?: { field: string, message: string }[]
}

function problemMessage(status: number, problem: Problem | null): string {
	if (problem?.errors?.length) {
		return problem.errors.map((error) => `${error.field}: ${error.message}`).join(', ')
	}
	return problem?.detail ?? problem?.title ?? `Request failed (${status})`
}

export async function api<T>(path: string, options: { method?: string, body?: unknown } = {}): Promise<T> {
	const headers = new Headers({ Accept: 'application/json' })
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
		throw new ApiError(0, 'The server cannot be reached.')
	})

	if (!response.ok) {
		const problem = await response.json().catch(() => null) as Problem | null
		throw new ApiError(response.status, problemMessage(response.status, problem))
	}
	if (response.status === 204) {
		return undefined as T
	}
	return await response.json() as T
}
