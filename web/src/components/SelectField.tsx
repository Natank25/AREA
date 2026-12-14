/*
** EPITECH PROJECT, 2026
** Area
** File description:
** SelectField
*/

import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'

type Props = {
	id: string
	value: string
	options: { value: string, label: string }[]
	placeholder?: string
	required?: boolean
	onChange: (value: string) => void
}

// A list of choices in the style of the application. The list of the browser cannot use our style.
export function SelectField({ id, value, options, placeholder, required, onChange }: Props) {
	return (
		<Select value={value} required={required} onValueChange={onChange}>
			<SelectTrigger id={id} className="w-full">
				<SelectValue placeholder={placeholder} />
			</SelectTrigger>
			<SelectContent>
				{options.map((option) => <SelectItem key={option.value} value={option.value}>{option.label}</SelectItem>)}
			</SelectContent>
		</Select>
	)
}
