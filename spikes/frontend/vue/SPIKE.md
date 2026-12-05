# Vue (Vite, TypeScript) - Web client

Goal: build a page that shows the answer of `GET /ping`.

Code: `poc/web/vue`. Time to do it from scratch (estimate): about 10 minutes.

## What was done

- Scaffold with `npm create vite@latest vue -- --template vue-ts`, then `npm install` (6 s).
- The page calls `/ping` and shows `ping: ok`. Same `PORT` variable and same proxy as the React spike.
- Check: headless Chromium showed `ping: ok`.

## Results

| Item | Value |
| --- | --- |
| Build time | 2.2 s |
| Bundle (gzip) | 25 kB |

## Notes

- No blocking problem. The single file component (`App.vue`) keeps script and template together.
- A builder library for Vue exists (Vue Flow). Not tested.
- Nobody in the team ships Vue today.

## Repeat

```sh
cd poc/web/vue && npm install && PORT=5173 npm run dev
```

## Sources

- Vite, getting started: https://vite.dev/guide/
- Vite, `server.port` and `server.proxy`: https://vite.dev/config/server-options.html
- Vue, introduction: https://vuejs.org/guide/introduction.html
