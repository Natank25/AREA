/*
** EPITECH PROJECT, 2026
** Area
** File description:
** use-load
*/

import { useEffect, useState } from 'react'
import { api } from '@/lib/api'

// Reads a server route. With refreshMs, reads it again after each interval.
// The server does not send Run changes to the browser.
export function useLoad<T>(path: string, refreshMs?: number) {
	const [data, setData] = useState<T>()
	const [error, setError] = useState<string>()
	const [version, setVersion] = useState(0)

	useEffect(() => {
		// Ignore an answer that arrives after the user leaves the page.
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
