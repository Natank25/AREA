/*
** EPITECH PROJECT, 2026
** Area
** File description:
** BlockPanel
*/

import { PanelRightClose, PanelRightOpen } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { BLOCK_DATA, type Block, type BlockKind } from '@/lib/builder'
import type { Capability, Catalog } from '@/lib/catalog'
import { useI18n } from '@/lib/i18n'

type ListProps = {
	title?: string
	blocks: Capability[]
	// Without a kind, the user cannot add these blocks.
	kind?: BlockKind
	onAdd: (block: Block) => void
}

const blockStyle = 'mt-1 w-full rounded-md border border-border bg-card p-2 text-left text-sm'

// One list of blocks, for example the Actions of one Service.
function BlockList({ title, blocks, kind, onAdd }: ListProps) {
	if (blocks.length === 0)
		return null

	return (
		<div className="mt-2">
			{title && <h4 className="text-xs uppercase tracking-wide text-muted-foreground">{title}</h4>}
			<ul>
				{blocks.map((block) => (
					<li key={block.key} title={block.description}>
						{kind ? (
							// A button works with a click and with the keyboard. It is also draggable.
							<button
								type="button"
								draggable
								className={`${blockStyle} cursor-grab hover:bg-muted`}
								onClick={() => onAdd({ kind, typeKey: block.key })}
								onDragStart={(event) => event.dataTransfer.setData(BLOCK_DATA, JSON.stringify({ kind, typeKey: block.key }))}
							>
								{block.name}
							</button>
						) : <p className={`${blockStyle} text-muted-foreground`}>{block.name}</p>}
					</li>
				))}
			</ul>
		</div>
	)
}

type PanelProps = {
	catalog?: Catalog
	error?: string
	open: boolean
	onToggle: () => void
	onAdd: (block: Block) => void
	// Show only the blocks of this kind.
	only?: BlockKind
	onShowAll: () => void
	// The settings of the selected block. They replace the list.
	settings?: ReactNode
	onBack: () => void
}

// The thin panel on the right of the canvas. It opens to show the blocks, or the settings of one block.
export function BlockPanel({ catalog, error, open, onToggle, onAdd, only, onShowAll, settings, onBack }: PanelProps) {
	const { t } = useI18n()
	const Icon = open ? PanelRightClose : PanelRightOpen
	const services = catalog?.services.filter((service) => !only || service[`${only}s`].length > 0)

	return (
		<aside aria-label={t('blocks')} className={`flex shrink-0 flex-col border-l border-border ${open ? (settings ? 'w-80' : 'w-64') : 'w-11'}`}>
			<Button variant="ghost" size="icon" className="m-1 self-start" aria-expanded={open} aria-controls="block-list" aria-label={t(open ? 'closePanel' : 'openPanel')} onClick={onToggle}>
				<Icon aria-hidden="true" />
			</Button>
			<div id="block-list" hidden={!open} className="overflow-y-auto px-3 pb-3">
				{settings ? (
					<>
						<Button type="button" variant="link" className="mb-2 px-0" onClick={onBack}>{t('backToBlocks')}</Button>
						{settings}
					</>
				) : (
					<>
						{only && <Button type="button" variant="link" className="mb-2 px-0" onClick={onShowAll}>{t('showAll')}</Button>}
						{error && <p role="alert" className="text-destructive">{error}</p>}
						{!catalog && !error && <p>{t('loading')}</p>}
						{services?.map((service) => (
							// "details" opens and closes with the mouse and the keyboard.
							// A new "key" opens the lists again when the user presses "+".
							<details key={`${service.key}-${only ?? 'all'}`} open={only !== undefined} className="mb-2">
								<summary className="cursor-pointer font-semibold">{service.name}</summary>
								{only !== 'reaction' && <BlockList title={t('actions')} blocks={service.actions} kind="action" onAdd={onAdd} />}
								{only !== 'action' && <BlockList title={t('reactions')} blocks={service.reactions} kind="reaction" onAdd={onAdd} />}
								{service.actions.length + service.reactions.length === 0 && <p className="text-sm">{t('nothingYet')}</p>}
							</details>
						))}
						{catalog && !only && (
							<details>
								<summary className="cursor-pointer font-semibold">{t('conditions')}</summary>
								<BlockList blocks={catalog.conditions} onAdd={onAdd} />
							</details>
						)}
					</>
				)}
			</div>
		</aside>
	)
}
