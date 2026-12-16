/*
** EPITECH PROJECT, 2026
** Area
** File description:
** BlockPanel
*/

import { PanelRightClose, PanelRightOpen } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { useCatalog, type Capability } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'

// One list of blocks, for example the Actions of one Service.
function BlockList({ title, blocks }: { title?: string, blocks: Capability[] }) {
	if (blocks.length === 0)
		return null

	return (
		<div className="mt-2">
			{title && <h4 className="text-xs uppercase tracking-wide text-muted-foreground">{title}</h4>}
			<ul>
				{blocks.map((block) => (
					<li key={block.key} title={block.description} className="mt-1 rounded-md border border-border bg-card p-2 text-sm">
						{block.name}
					</li>
				))}
			</ul>
		</div>
	)
}

// The thin panel on the right of the canvas. It opens to show the blocks of each Service.
export function BlockPanel() {
	const { t } = useI18n()
	const { catalog, error } = useCatalog()
	const [open, setOpen] = useState(false)
	const Icon = open ? PanelRightClose : PanelRightOpen

	return (
		<aside aria-label={t('blocks')} className={`flex shrink-0 flex-col border-l border-border ${open ? 'w-64' : 'w-11'}`}>
			<Button variant="ghost" size="icon" className="m-1 self-start" aria-expanded={open} aria-controls="block-list" aria-label={t(open ? 'closePanel' : 'openPanel')} onClick={() => setOpen(!open)}>
				<Icon aria-hidden="true" />
			</Button>
			<div id="block-list" hidden={!open} className="overflow-y-auto px-3 pb-3">
				{error && <p role="alert" className="text-destructive">{error}</p>}
				{!catalog && !error && <p>{t('loading')}</p>}
				{catalog?.services.map((service) => (
					// "details" opens and closes with the mouse and the keyboard.
					<details key={service.key} className="mb-2">
						<summary className="cursor-pointer font-semibold">{service.name}</summary>
						<BlockList title={t('actions')} blocks={service.actions} />
						<BlockList title={t('reactions')} blocks={service.reactions} />
						{service.actions.length + service.reactions.length === 0 && <p className="text-sm">{t('nothingYet')}</p>}
					</details>
				))}
				{catalog && (
					<details>
						<summary className="cursor-pointer font-semibold">{t('conditions')}</summary>
						<BlockList blocks={catalog.conditions} />
					</details>
				)}
			</div>
		</aside>
	)
}
