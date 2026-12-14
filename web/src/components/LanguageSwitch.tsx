/*
** EPITECH PROJECT, 2026
** Area
** File description:
** LanguageSwitch
*/

import { Button } from '@/components/ui/button'
import { useI18n } from '@/lib/i18n'

// The button shows the other language, written in that language.
export function LanguageSwitch() {
	const { language, setLanguage } = useI18n()
	const other = language === 'en' ? 'fr' : 'en'

	return (
		<Button variant="outline" lang={other} onClick={() => setLanguage(other)}>
			{other === 'fr' ? 'Français' : 'English'}
		</Button>
	)
}
