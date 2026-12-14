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
			errors?: { field?: string; message?: string }[]
		} | null
		const validationErrors = problem?.errors
			?.map((error) => error.field && error.message ? `${error.field}: ${error.message}` : error.message)
			.filter((message): message is string => Boolean(message))
		const message = validationErrors?.length
			? validationErrors.join('. ')
			: problem?.detail ?? problem?.message ?? problem?.title ?? `Request failed (${response.status})`
		throw new ApiError(
			message,
			response.status,
		)
	}
	if (response.status === 204) {
		return undefined as T
	}
	return response.json() as Promise<T>
}
