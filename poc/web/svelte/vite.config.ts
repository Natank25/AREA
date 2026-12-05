import { defineConfig } from 'vite'
import { svelte } from '@sveltejs/vite-plugin-svelte'

export default defineConfig({
  plugins: [svelte()],
  server: { port: Number(process.env.PORT ?? 5173), proxy: { '/ping': 'http://localhost:8080' } },
})
