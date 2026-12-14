const API_BASE = '/api/v1'

export class ApiError extends Error {
	readonly status: number

	constructor(message: string, status: number) {
		super(message)
		this.status = status
	}
}

export async function apiRequest<T>(
	path: string,
	token?: string,
	options: RequestInit = {},
): Promise<T> {
	const headers = new Headers(options.headers)
	if (options.body && !headers.has('Content-Type')) {
		headers.set('Content-Type', 'application/json')
	}
	if (token) {
		headers.set('Authorization', `Bearer ${token}`)
	}

	const response = await fetch(`${API_BASE}${path}`, {
		...options,
		headers,
		cache: 'no-store',
	})
	if (!response.ok) {
		const problem = await response.json().catch(() => null) as {
			detail?: string
			title?: string
			message?: string
		} | null
		throw new ApiError(
			problem?.detail ?? problem?.message ?? problem?.title ?? `Request failed (${response.status})`,
			response.status,
		)
	}
	if (response.status === 204) {
		return undefined as T
	}
	return response.json() as Promise<T>
}
