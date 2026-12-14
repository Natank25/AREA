/*
** EPITECH PROJECT, 2026
** Area
** File description:
** catalog
*/

import { useEffect, useState } from 'react'
import { api } from '@/lib/api'

// The server describes its services and nodes in the catalogue. The web client does not hard-code them.
// These types give only the shape of the answer of GET /catalog.

export type Parameter = { key: string, name: string, type: string, required: boolean, description: string }

// A value that a node publishes. A later node reads it with {{ nodeKey.key }}.
export type Output = { key: string, name: string, type: string, description: string }

export type Capability = {
	key: string
	name: string
	description: string
	parameters: Parameter[]
	outputs: Output[]
}

export type Service = {
	key: string
	name: string
	description: string
	requiresOauth: boolean
	actions: Capability[]
	reactions: Capability[]
}

export type Catalog = { services: Service[], conditions: Capability[] }

export function useCatalog() {
	const [catalog, setCatalog] = useState<Catalog>()
	const [error, setError] = useState<string>()

	useEffect(() => {
		api<Catalog>('/catalog').then(setCatalog).catch((failure: Error) => setError(failure.message))
	}, [])

	return { catalog, error }
}
