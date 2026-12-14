/*
** EPITECH PROJECT, 2026
** Area
** File description:
** vite.config
*/

import path from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
	plugins: [react(), tailwindcss()],
	// Only "npm run dev" uses this. It sends /api to the server. In Docker Compose, Traefik does this.
	server: {
		proxy: {
			'/api': 'http://localhost:8080',
		},
	},
	resolve: {
		alias: {
			'@': path.resolve(import.meta.dirname, './src'),
		},
	},
})
