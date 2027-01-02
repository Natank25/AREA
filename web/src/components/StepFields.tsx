/*
** EPITECH PROJECT, 2026
** Area
** File description:
** StepFields
*/

import { useI18n } from '@/lib/i18n'
import { DryRunPreview } from '@/components/DryRunPreview'
import { SelectField } from '@/components/SelectField'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import type { Capability } from '@/lib/catalog'
import type { Step } from '@/lib/workflow'

type Props = {
	title: string
	step: Step
	// The choices for this node, read from the catalogue.
	capabilities: Capability[]
	// The values of earlier nodes that this node can read.
	references: string[]
	onChange: (step: Step) => void
	onRemove?: () => void
}

// The fields of one node: the type, then the parameters from the catalogue.
// A new type removes the old settings, because they belong to the old type.
export function StepFields({ title, step, capabilities, references, onChange, onRemove }: Props) {
	const { t } = useI18n()
	const capability = capabilities.find((item) => item.key === step.typeKey)

	function set(key: string, value: string | boolean) {
		onChange({ ...step, config: { ...step.config, [key]: value } })
	}

	return (
		<fieldset className="mb-4 rounded-lg border p-3">
			<legend className="px-1 font-semibold">{title} ({step.key})</legend>
			<Label htmlFor={step.key} className="mb-1">{t('type')}</Label>
			<SelectField
				id={step.key}
				required
				placeholder={t('selectType')}
				value={step.typeKey}
				options={capabilities.map((item) => ({ value: item.key, label: item.name }))}
				onChange={(typeKey) => onChange({ ...step, typeKey, config: {} })}
			/>
			{capability?.parameters.map((parameter) => {
				const id = `${step.key}-${parameter.key}`
				return (
					<div key={id} className="mt-2">
						<Label htmlFor={id} className="mb-1">
							{parameter.name}{parameter.required ? '' : ` (${t('optional')})`}
						</Label>
						{parameter.type === 'boolean' ? (
							<SelectField
								id={id}
								value={String(step.config[parameter.key] ?? 'default')}
								options={[{ value: 'default', label: t('default') }, { value: 'true', label: t('yes') }, { value: 'false', label: t('no') }]}
								onChange={(value) => set(parameter.key, value === 'default' ? '' : value === 'true')}
							/>
						) : (
							<Input id={id} required={parameter.required} value={String(step.config[parameter.key] ?? '')} onChange={(event) => set(parameter.key, event.target.value)} />
						)}
						<p className="text-sm text-muted-foreground">{parameter.description}</p>
						{parameter.type !== 'boolean' && references.length > 0 && (
							<div className="mt-1 flex flex-wrap items-center gap-1">
								<span className="text-sm">{t('insert')}:</span>
								{references.map((reference) => (
									<Button key={reference} type="button" variant="secondary" size="xs" aria-label={`${t('insert')} ${reference}: ${parameter.name}`} onClick={() => set(parameter.key, `${step.config[parameter.key] ?? ''}${reference}`)}>
										{reference}
									</Button>
								))}
							</div>
						)}
					</div>
				)
			})}
			{capability?.dryRun && <DryRunPreview key={step.typeKey} step={step} />}
			{onRemove && <Button type="button" variant="outline" className="mt-3" onClick={onRemove}>{t('remove')}</Button>}
		</fieldset>
	)
}
