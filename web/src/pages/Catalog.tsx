/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Catalog
*/

import { Link } from 'react-router'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useCatalog, type Capability } from '@/lib/catalog'

function CapabilityList({ title, capabilities }: { title: string, capabilities: Capability[] }) {
	if (capabilities.length === 0)
		return null

	return (
		<section className="mt-3">
			<h3 className="font-semibold">{title}</h3>
			<ul>
				{capabilities.map((capability) => (
					<li key={capability.key} className="mt-2">
						<p>{capability.name}</p>
						<p className="text-sm text-muted-foreground">{capability.description}</p>
						{capability.parameters.length > 0 && (
							<p className="text-sm">
								Settings: {capability.parameters.map((parameter) => parameter.name).join(', ')}
							</p>
						)}
						{capability.outputs.length > 0 && (
							<p className="text-sm">
								Gives: {capability.outputs.map((output) => output.name).join(', ')}
							</p>
						)}
					</li>
				))}
			</ul>
		</section>
	)
}

export default function Catalog() {
	const { catalog, error } = useCatalog()

	return (
		<main className="mx-auto max-w-2xl p-4">
			<p className="mb-2"><Link to="/" className="underline">Home</Link></p>
			<h1 className="mb-4 text-2xl font-bold">Services</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{!catalog && !error && <p>Loading...</p>}
			{catalog?.services.map((service) => (
				<Card key={service.key} className="mb-4">
					<CardHeader>
						<CardTitle><h2>{service.name}</h2></CardTitle>
						<CardDescription>{service.description}</CardDescription>
					</CardHeader>
					<CardContent>
						<CapabilityList title="Actions" capabilities={service.actions} />
						<CapabilityList title="Reactions" capabilities={service.reactions} />
						{service.actions.length + service.reactions.length === 0 && <p>No Action or Reaction yet.</p>}
					</CardContent>
				</Card>
			))}
			{catalog && <CapabilityList title="Conditions" capabilities={catalog.conditions} />}
		</main>
	)
}
