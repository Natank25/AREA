/*
** EPITECH PROJECT, 2026
** Area
** File description:
** connections
*/

import { api } from '@/lib/api'

// A Service that the user connected. The server never sends the tokens.
export type Connection = {
	serviceKey: string
	// "active" works. Another status means that the user must connect the Service again.
	status: string
	scopes: string[]
	expiresAt: string | null
}

// The page where the provider sends the user back. The server must list this address in AREA_CLIENTS_REDIRECT_URIS.
export const CALLBACK_PATH = '/oauth/done'

export async function listConnections(): Promise<Connection[]> {
	return (await api<{ connections: Connection[] }>('/connections')).connections
}

// The address of the provider page where the user accepts the connection.
export async function authorizationUrl(service: string): Promise<string> {
	const redirectUri = encodeURIComponent(`${window.location.origin}${CALLBACK_PATH}`)
	const answer = await api<{ authorizationUrl: string }>(`/connections/${service}/authorize?redirectUri=${redirectUri}`)
	return answer.authorizationUrl
}

// Attaches the Service to the user with the one-time code of the callback. The code expires after 60 seconds.
export function finishConnection(service: string, code: string): Promise<Connection> {
	return api<Connection>(`/connections/${service}/exchange`, { method: 'POST', body: { code } })
}

// Removes the connection and its tokens. A second call does nothing.
export function disconnect(service: string): Promise<void> {
	return api<void>(`/connections/${service}`, { method: 'DELETE' })
}

export type Callback = { service: string, code: string } | { service: string, error: string }

// Reads the address of the callback page: a Service, then a code or an error.
// Without a Service, or without a code and an error, the address is not a callback.
export function readCallback(search: string): Callback | null {
	const parameters = new URLSearchParams(search)
	const service = parameters.get('service')
	const code = parameters.get('code')
	const error = parameters.get('error')

	if (!service)
		return null
	if (code)
		return { service, code }
	if (error)
		return { service, error }
	return null
}
