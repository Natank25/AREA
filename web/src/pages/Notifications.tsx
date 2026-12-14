/*
** EPITECH PROJECT, 2026
** Area
** File description:
** Notifications
*/

import { useI18n } from '@/lib/i18n'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { useLoad } from '@/lib/use-load'

type Notification = { id: string, title: string, body: string | null, createdAt: string, readAt: string | null }

export default function Notifications() {
	const { t, language } = useI18n()
	// The server gives the 20 newest notifications.
	const { data, error, reload } = useLoad<{ notifications: Notification[] }>('/notifications', 3000)

	async function readAll() {
		await api('/notifications/read-all', { method: 'POST' })
		reload()
	}

	return (
		<main className="mx-auto max-w-2xl p-4">
			<h1 className="mb-4 text-2xl font-bold">{t('notifications')}</h1>
			{error && <p role="alert" className="text-destructive">{error}</p>}
			{!data && !error && <p>{t('loading')}</p>}
			{data?.notifications.length === 0 && <p>{t('noNotification')}</p>}
			{data?.notifications.some((item) => !item.readAt) && (
				<Button variant="outline" className="mb-3" onClick={() => void readAll()}>{t('markAllRead')}</Button>
			)}
			<ul>
				{data?.notifications.map((item) => (
					<li key={item.id} className="mb-3 rounded-lg border p-3">
						<p className={item.readAt ? '' : 'font-semibold'}>{item.title}{!item.readAt && ` (${t('unread')})`}</p>
						{item.body && <p className="break-words">{item.body}</p>}
						<p className="text-sm text-muted-foreground">{new Date(item.createdAt).toLocaleString(language)}</p>
					</li>
				))}
			</ul>
		</main>
	)
}
