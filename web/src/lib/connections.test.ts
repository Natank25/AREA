/*
** EPITECH PROJECT, 2026
** Area
** File description:
** connections.test
*/

import { afterEach, describe, expect, it, vi } from 'vitest'
import { authorizationUrl, finishConnection, readCallback } from './connections'

// Each test uses a false server answer, and keeps the request that the web client sends.
function answer(body: unknown) {
	vi.stubGlobal('localStorage', { getItem: () => 'token' })
	vi.stubGlobal('navigator', { language: 'en' })
	vi.stubGlobal('window', { location: { origin: 'http://localhost:8082' } })
	const fetch = vi.fn<(path: string, options?: RequestInit) => Promise<Response>>(
		() => Promise.resolve(new Response(JSON.stringify(body), { status: 200 })),
	)
	vi.stubGlobal('fetch', fetch)
	return fetch
}

afterEach(() => vi.unstubAllGlobals())

describe('readCallback', () => {
	// Test: the provider accepted the connection.
	// Expected: the Service and the one-time code.
	it('reads the code', () => {
		expect(readCallback('?service=google&code=abc')).toEqual({ service: 'google', code: 'abc' })
	})

	// Test: the user refused the connection on the provider page.
	// Expected: the Service and the error code of the server.
	it('reads the error', () => {
		expect(readCallback('?service=google&error=access_denied')).toEqual({ service: 'google', error: 'access_denied' })
	})

	// Test: an address without a Service, or without a code and an error.
	// Expected: not a callback.
	it('refuses an incomplete address', () => {
		expect(readCallback('?code=abc')).toBeNull()
		expect(readCallback('?service=google')).toBeNull()
	})
})

describe('connection requests', () => {
	// Test: ask for the provider page of Google.
	// Expected: the request gives the callback page of the web client as redirectUri.
	it('sends the callback page as redirectUri', async () => {
		const fetch = answer({ authorizationUrl: 'https://accounts.google.com/auth' })

		expect(await authorizationUrl('google')).toBe('https://accounts.google.com/auth')
		expect(fetch.mock.calls[0][0]).toBe('/api/v1/connections/google/authorize?redirectUri=http%3A%2F%2Flocalhost%3A8082%2Foauth%2Fdone')
	})

	// Test: finish the connection with the code of the callback.
	// Expected: a POST to the exchange route, with the code in the body.
	it('sends the code to the exchange route', async () => {
		const fetch = answer({ serviceKey: 'google', status: 'active', scopes: [], expiresAt: null })

		await finishConnection('google', 'abc')

		const [path, options] = fetch.mock.calls[0]
		expect(path).toBe('/api/v1/connections/google/exchange')
		expect(options?.method).toBe('POST')
		expect(JSON.parse(options?.body as string)).toEqual({ code: 'abc' })
	})
})
