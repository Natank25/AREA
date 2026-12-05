# Svelte (Vite, TypeScript) - Web client

Goal: build a page that shows the answer of `GET /ping`.

Code: `poc/web/svelte`. Time to do it from scratch (estimate): about 10 minutes.

## What was done

- Scaffold with `npm create vite@latest svelte -- --template svelte-ts`, then `npm install` (6 s).
- The page calls `/ping` and shows `ping: ok`. Same `PORT` variable and same proxy as the React spike.
- Check: headless Chromium showed `ping: ok`.

## Results

| Item | Value |
| --- | --- |
| Build time | 0.7 s |
| Bundle (gzip) | 14 kB |

## Notes

- Smallest bundle of the three.
- One trap: the Vite plugin is a named export (`import { svelte } from '@sveltejs/vite-plugin-svelte'`).
  A default import fails at build.
- A builder library for Svelte exists (Svelte Flow). Not tested.
- Nobody in the team ships Svelte today.

## Repeat

```sh
cd poc/web/svelte && npm install && PORT=5173 npm run dev
```

## Sources

- Vite, getting started: https://vite.dev/guide/
- Vite, `server.port` and `server.proxy`: https://vite.dev/config/server-options.html
- Svelte, overview: https://svelte.dev/docs/svelte/overview
- Vite plugin for Svelte: https://github.com/sveltejs/vite-plugin-svelte
