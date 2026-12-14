/*
** EPITECH PROJECT, 2026
** Area
** File description:
** main
*/

import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import './index.css'
import App from './App.tsx'
import { I18nProvider } from './components/I18nProvider.tsx'
import { AuthProvider } from './components/AuthProvider.tsx'

createRoot(document.getElementById('root')!).render(
	<StrictMode>
		<BrowserRouter>
			<I18nProvider>
				<AuthProvider>
					<App />
				</AuthProvider>
			</I18nProvider>
		</BrowserRouter>
	</StrictMode>,
)
