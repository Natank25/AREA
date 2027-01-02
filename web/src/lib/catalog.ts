/*
** EPITECH PROJECT, 2026
** Area
** File description:
** catalog
*/

import { useEffect, useState } from 'react'
import { api } from '@/lib/api'
import { catalogFr } from '@/lib/catalog-fr'
import { useI18n } from '@/lib/i18n'

// The server describes its services and nodes. The web client does not hard-code them.
// These types give the shape of GET /catalog.

export type Parameter = { key: string, name: string, type: string, required: boolean, description: string }

// A value that a node publishes. A later node reads it with {{ nodeKey.key }}.
export type Output = { key: string, name: string, type: string, description: string }

export type Capability = {
	key: string
	name: string
	description: string
	parameters: Parameter[]
	outputs: Output[]
	category: string
	type: 'action' | 'reaction' | 'condition' | 'loop'
	tags: string[]
	// True when POST /reactions/{key}/dry-run can show what the block would send.
	dryRun: boolean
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

type Named = { name: string, description: string }

// Changes the name and the description of one item. The other fields stay the same.
function french<T extends Named>(item: T): T {
	return { ...item, name: catalogFr[item.name] ?? item.name, description: catalogFr[item.description] ?? item.description }
}

// Translates a node, its parameters and its outputs.
function frenchCapability(capability: Capability): Capability {
	return { ...french(capability), parameters: capability.parameters.map(french), outputs: capability.outputs.map(french) }
}

function frenchCatalog({ services, conditions }: Catalog): Catalog {
	return {
		services: services.map((service) => ({
			...french(service),
			actions: service.actions.map(frenchCapability),
			reactions: service.reactions.map(frenchCapability),
		})),
		conditions: conditions.map(frenchCapability),
	}
}

// Reads the catalogue one time. In French, the texts are translated.
export function useCatalog() {
	const { language } = useI18n()
	const [catalog, setCatalog] = useState<Catalog>()
	const [error, setError] = useState<string>()

	useEffect(() => {
		api<Catalog>('/catalog').then(setCatalog).catch((failure: Error) => setError(failure.message))
	}, [])

	return { catalog: catalog && language === 'fr' ? frenchCatalog(catalog) : catalog, error }
}
