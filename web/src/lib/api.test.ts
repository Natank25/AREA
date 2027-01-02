/*
** EPITECH PROJECT, 2026
** Area
** File description:
** api.test
*/

import { afterEach, describe, expect, it, vi } from 'vitest'
import { api } from './api'

// No token, and an English browser.
function english() {
	vi.stubGlobal('localStorage', { getItem: () => null })
	vi.stubGlobal('navigator', { language: 'en' })
}

// Each test uses a false server answer. No real server is necessary.
function answer(status: number, body: unknown) {
	english()
	vi.stubGlobal('fetch', vi.fn(() => Promise.resolve(new Response(JSON.stringify(body), { status }))))
}

afterEach(() => vi.unstubAllGlobals())

// api sends every request of the web client to the server.
// These tests check the error message that the user sees when a request fails.
describe('api', () => {
	// Test: the server refuses a Workflow and gives the reason.
	// Expected: the user sees the reason of the server.
	it('gives the message of the server when a request fails', async () => {
		answer(400, { detail: 'A workflow must have at least one reaction' })

		await expect(api('/workflows', { method: 'POST', body: {} })).rejects.toMatchObject(
			{ status: 400, message: 'A workflow must have at least one reaction' },
		)
	})

	// Test: the server refuses one field of a form.
	// Expected: the message gives the field name and the problem.
	it('names each refused field', async () => {
		answer(400, { errors: [{ field: 'name', message: 'must not be blank' }] })

		await expect(api('/workflows')).rejects.toThrow('name: must not be blank')
	})

	// Test: the network fails and no answer arrives.
	// Expected: the user sees "The server cannot be reached."
	it('says when the server cannot be reached', async () => {
		english()
		vi.stubGlobal('fetch', vi.fn(() => Promise.reject(new TypeError('network'))))

		await expect(api('/catalog')).rejects.toThrow('The server cannot be reached.')
	})

	// Test: the user chose French in the app, but the browser is in English.
	// Expected: the request asks the server for French.
	it('sends the language that the user chose', async () => {
		const fetch = vi.fn<typeof globalThis.fetch>(() => Promise.resolve(new Response('{}', { status: 200 })))
		vi.stubGlobal('localStorage', { getItem: (key: string) => key === 'area.language' ? 'fr' : null })
		vi.stubGlobal('navigator', { language: 'en' })
		vi.stubGlobal('fetch', fetch)

		await api('/catalog')

		expect(new Headers(fetch.mock.calls[0][1]?.headers).get('Accept-Language')).toBe('fr')
	})
})
