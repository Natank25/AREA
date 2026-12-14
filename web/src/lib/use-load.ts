/*
** EPITECH PROJECT, 2026
** Area
** File description:
** use-load
*/

import { useEffect, useState } from 'react'
import { api } from '@/lib/api'

// Reads a route of the server. With refreshMs, reads it again at that interval,
// because the server does not tell the browser when a Run changes.
export function useLoad<T>(path: string, refreshMs?: number) {
	const [data, setData] = useState<T>()
	const [error, setError] = useState<string>()
	const [version, setVersion] = useState(0)

	useEffect(() => {
		// An answer can arrive after the user left the page. Then we ignore it.
		let active = true
		const load = () => api<T>(path)
			.then((value) => { if (active) { setData(value); setError(undefined) } })
			.catch((failure: Error) => { if (active) setError(failure.message) })

		void load()
		const timer = refreshMs ? window.setInterval(load, refreshMs) : undefined
		return () => { active = false; window.clearInterval(timer) }
	}, [path, refreshMs, version])

	return { data, error, reload: () => setVersion((current) => current + 1) }
}
