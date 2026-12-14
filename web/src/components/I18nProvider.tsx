/*
** EPITECH PROJECT, 2026
** Area
** File description:
** I18nProvider
*/

import { useEffect, useState, type ReactNode } from 'react'
import { getLanguage, I18nContext, saveLanguage, translate, type Language } from '@/lib/i18n'

export function I18nProvider({ children }: { children: ReactNode }) {
	const [language, setCurrent] = useState<Language>(getLanguage)

	// Screen readers use this to pronounce the page.
	useEffect(() => {
		document.documentElement.lang = language
	}, [language])

	function setLanguage(next: Language) {
		saveLanguage(next)
		setCurrent(next)
	}

	return <I18nContext value={{ language, setLanguage, t: (key) => translate(key) }}>{children}</I18nContext>
}
