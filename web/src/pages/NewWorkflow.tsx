/*
** EPITECH PROJECT, 2026
** Area
** File description:
** NewWorkflow
*/

import { useI18n } from '@/lib/i18n'
import { useRef, useState, type FormEvent } from 'react'
import { SelectField } from '@/components/SelectField'
import { StepFields } from '@/components/StepFields'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { api } from '@/lib/api'
import { useCatalog, type Capability } from '@/lib/catalog'
import { toNodes, type Draft, type Step } from '@/lib/workflow'

const emptyStep = (key: string): Step => ({ key, typeKey: '', config: {} })

// The values that these nodes publish, written as the user must type them.
function referencesOf(steps: Step[], capabilities: Capability[]) {
	return steps.flatMap((step) => {
		const capability = capabilities.find((item) => item.key === step.typeKey)
		return (capability?.outputs ?? []).map((output) => `{{ ${step.key}.${output.key} }}`)
	})
}

export default function NewWorkflow() {
	const { t } = useI18n()
	const { catalog, error: catalogError } = useCatalog()
	const [draft, setDraft] = useState<Draft>({
		name: '',
		action: emptyStep('action'),
		condition: null,
		reactions: [emptyStep('reaction_1')],
		otherwise: [],
	})
	const [error, setError] = useState<string>()
	const [saved, setSaved] = useState(false)
	const [pending, setPending] = useState(false)
	// Do not use a removed Reaction number again. This keeps the references correct.
	const lastReaction = useRef(1)

	const actions = catalog?.services.flatMap((service) => service.actions) ?? []
	const reactionTypes = catalog?.services.flatMap((service) => service.reactions) ?? []
	const conditions = catalog?.conditions ?? []
	const actionReferences = referencesOf([draft.action], actions)

	function change(part: Partial<Draft>) {
		// Copy the current form, then replace only the fields that "part" gives.
		setDraft((current) => ({ ...current, ...part }))
		setSaved(false)
	}

	async function save(event: FormEvent) {
		event.preventDefault()
		setError(undefined)
		setPending(true)
		try {
			await api('/workflows', { method: 'POST', body: { name: draft.name, nodes: toNodes(draft) } })
			setSaved(true)
		} catch (failure) {
			// Show the message of the server.
			setError((failure as Error).message)
		} finally {
			setPending(false)
		}
	}

	// One branch of Reactions.
	// A Reaction can read the Action and the Reactions before it in the same branch: the two lists are joined.
	// "Add a Reaction" copies the list and puts a new Reaction at the end.
	function branch(title: string, name: 'reactions' | 'otherwise') {
		const steps = draft[name]

		return (
			<section className="mb-4">
				<h2 className="mb-2 text-lg font-semibold">{title}</h2>
				{steps.map((step, index) => (
					<StepFields
						key={step.key}
						title={t('reaction')}
						step={step}
						capabilities={reactionTypes}
						references={[...actionReferences, ...referencesOf(steps.slice(0, index), reactionTypes)]}
						onChange={(next) => change({ [name]: steps.map((item) => item.key === next.key ? next : item) })}
						onRemove={() => change({ [name]: steps.filter((item) => item.key !== step.key) })}
					/>
				))}
				<Button type="button" variant="outline" onClick={() => change({ [name]: [...steps, emptyStep(`reaction_${++lastReaction.current}`)] })}>
					{t('addReaction')}
				</Button>
			</section>
		)
	}

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('newWorkflow')}</h1>
			{catalogError && <p role="alert" className="text-destructive">{catalogError}</p>}
			{!catalog && !catalogError && <p>{t('loading')}</p>}
			{catalog && (
				<form onSubmit={save}>
					<Label htmlFor="name" className="mb-1">{t('name')}</Label>
					<Input id="name" className="mb-4" required maxLength={100} value={draft.name} onChange={(event) => change({ name: event.target.value })} />
					<StepFields title={t('action')} step={draft.action} capabilities={actions} references={[]} onChange={(action) => change({ action })} />

					<Label htmlFor="has-condition" className="mb-1">{t('condition')}</Label>
					<div className="mb-4">
						<SelectField
							id="has-condition"
							value={draft.condition ? 'yes' : 'no'}
							options={[{ value: 'no', label: t('noCondition') }, { value: 'yes', label: t('oneCondition') }]}
							onChange={(value) => change(value === 'yes' ? { condition: emptyStep('condition') } : { condition: null, otherwise: [] })}
						/>
					</div>
					{draft.condition && (
						<StepFields title={t('condition')} step={draft.condition} capabilities={conditions} references={actionReferences} onChange={(condition) => change({ condition })} />
					)}

					{branch(t(draft.condition ? 'ifTrue' : 'reactions'), 'reactions')}
					{draft.condition && branch(t('ifFalse'), 'otherwise')}

					{error && <p role="alert" className="mb-2 text-destructive">{error}</p>}
					{saved && <p role="status" className="mb-2">{t('saved')}</p>}
					<Button type="submit" disabled={pending || saved}>{t('save')}</Button>
				</form>
			)}
		</main>
	)
}
