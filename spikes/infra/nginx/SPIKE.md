# nginx - Serve the web client

Goal: build the React spike in a Docker image, then serve it with nginx. Client-side routes must work.

Code: `poc/infra/nginx`. Time to do it from scratch (estimate): about 20 minutes.

## What was done

- A multi-stage `Dockerfile`. Stage 1 (`node:24-alpine`) builds `poc/web/react`. Stage 2 serves the `dist` folder.
- Stage 2 uses `nginxinc/nginx-unprivileged:alpine`. nginx runs as user 101, not as root, and listens on port 8080.
- `nginx.conf` sends `index.html` for unknown paths, so a route like `/workflows/42` works after a page reload.
- Files in `/assets/` have a hash in their name. nginx tells the browser to keep them one year.
  `index.html` is never kept, so a new deploy is visible at once.
- A missing file in `/assets/` gives 404, not `index.html`.
- `server_tokens off` hides the nginx version in errors.
- `poc/.dockerignore` keeps `node_modules` and `dist` out of the build.

## Results

| Check | Result |
| --- | --- |
| `GET /` | 200, `text/html`, `Cache-Control: no-cache` |
| `GET /workflows/42` | 200, `index.html` |
| `GET /assets/<file>.js` | 200, `Cache-Control: public, max-age=31536000, immutable` |
| `GET /assets/nope.js` | 404 |
| User in the container | 101 (not root) |
| Image size | 91.8 MB |
| Build time | 24 s first build, 1 s when only `nginx.conf` changes |

## Notes

- The first try set the cache header two times (`expires` and `add_header`). One `add_header` line is enough.
- The page calls `/ping`. Here no server answers. The reverse proxy (Traefik spike) will send `/api` to the server.
- The spike React project has no `package-lock.json`, so the build uses `npm install`. The real client must commit
  the lock file and use `npm ci`, for a reproducible build.
- `Dockerfile.dockerignore` next to the `Dockerfile` works only with BuildKit. The legacy builder ignores it.
  A `.dockerignore` at the root of the build context works with both.
- Not tested: gzip, security headers (CSP, `X-Content-Type-Options`), HTTPS. HTTPS will be on the reverse proxy.
- nginx can also serve the Android APK as a static file, for the Compose stack (#52).

## Repeat

From the root of the repository:

```sh
docker build -t area-web-nginx -f poc/infra/nginx/Dockerfile poc
docker run --rm -p 8081:8080 area-web-nginx
curl -i localhost:8081/workflows/42
```

## Sources

- nginx, `try_files`: https://nginx.org/en/docs/http/ngx_http_core_module.html#try_files
- nginx, `add_header`: https://nginx.org/en/docs/http/ngx_http_headers_module.html#add_header
- nginx unprivileged image: https://hub.docker.com/r/nginxinc/nginx-unprivileged
- Docker, multi-stage builds: https://docs.docker.com/build/building/multi-stage/
- Docker, `.dockerignore`: https://docs.docker.com/build/concepts/context/#dockerignore-files
- Vite, deploy a static site: https://vite.dev/guide/static-deploy.html
