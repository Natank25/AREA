# React (Vite, TypeScript) - Web client

Goal: build a page that shows the answer of `GET /ping`, then draw a small workflow graph.

Code: `poc/web/react`. Time to do it from scratch (estimate): about 15 minutes.

## What was done

- Scaffold with `npm create vite@latest react -- --template react-ts`, then `npm install` (16 s).
- The page calls `/ping` and shows `ping: ok`. The port comes from the `PORT` variable (see `vite.config.ts`).
  The Vite proxy sends `/ping` to the server on port 8080.
- Added React Flow (`@xyflow/react`, 5 s to install). The page draws three connected nodes: trigger, condition, reaction.
- Check: the page was loaded in headless Chromium. The DOM contained `ping: ok` and three `react-flow__node` elements.

## Results

| Item | Value |
| --- | --- |
| Build time | 0.6 s |
| Bundle (gzip) | 69 kB without React Flow, 153 kB with it |

## Notes

- A ready library exists for the workflow builder (React Flow). It worked in one try.
- No blocking problem. Documentation of Vite and React Flow was enough for the spike.
- Not tested: forms, i18n, accessibility audit.

## Repeat

```sh
cd poc/web/react && npm install && PORT=5173 npm run dev
```

The server must answer `GET /ping` on port 8080.

## Sources

- Vite, getting started: https://vite.dev/guide/
- Vite, `server.port` and `server.proxy`: https://vite.dev/config/server-options.html
- React, `useEffect` (fetch data): https://react.dev/reference/react/useEffect
- React Flow, learn: https://reactflow.dev/learn
