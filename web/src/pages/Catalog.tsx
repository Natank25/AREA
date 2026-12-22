/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Catalog
*/

import { useI18n } from '@/lib/i18n'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { ConnectionControls } from '@/components/ConnectionControls'
import { useCatalog, type Capability } from '@/lib/catalog'
import type { Connection } from '@/lib/connections'
import { useLoad } from '@/lib/use-load'

function CapabilityList({ title, capabilities }: { title: string, capabilities: Capability[] }) {
	const { t } = useI18n()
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
								{t('settings')}: {capability.parameters.map((parameter) => parameter.name).join(', ')}
							</p>
						)}
						{capability.outputs.length > 0 && (
							<p className="text-sm">
								{t('gives')}: {capability.outputs.map((output) => output.name).join(', ')}
							</p>
						)}
					</li>
				))}
			</ul>
		</section>
	)
}

export default function Catalog() {
	const { t } = useI18n()
	const { catalog, error } = useCatalog()
	const connections = useLoad<{ connections: Connection[] }>('/connections')

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('services')}</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{connections.error && <p role="alert" className="text-destructive">{connections.error}</p>}
			{!catalog && !error && <p>{t('loading')}</p>}
			{catalog?.services.map((service) => (
				<Card key={service.key} className="mb-4">
					<CardHeader>
						<CardTitle><h2>{service.name}</h2></CardTitle>
						<CardDescription>{service.description}</CardDescription>
						{service.requiresOauth && connections.data && (
							<ConnectionControls
								service={service.key}
								name={service.name}
								connection={connections.data.connections.find((item) => item.serviceKey === service.key)}
								onChange={connections.reload}
							/>
						)}
					</CardHeader>
					<CardContent>
						<CapabilityList title={t('actions')} capabilities={service.actions} />
						<CapabilityList title={t('reactions')} capabilities={service.reactions} />
						{service.actions.length + service.reactions.length === 0 && <p>{t('nothingYet')}</p>}
					</CardContent>
				</Card>
			))}
			{catalog && <CapabilityList title={t('conditions')} capabilities={catalog.conditions} />}
		</main>
	)
}
