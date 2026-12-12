# Traefik - Reverse proxy

Goal: put one entry point in front of the web client and the server. `/api` goes to the server. All other paths go to
the web client.

Code: `poc/infra/traefik`. Time to do it from scratch (estimate): about 30 minutes.

## What was done

- `compose.yaml` starts three containers: `proxy` (Traefik), `web` (the image of the nginx spike) and `api`.
- `api` is `traefik/whoami`, a test server. It answers with the request that it gets. It replaces the real server.
- Only `proxy` publishes a port (8082 on the host). `web` and `api` are not reachable from the host.
- Traefik reads its routes from a file (`dynamic.yml`), not from the Docker socket.
- The `strip-api` middleware removes `/api` from the path. The server gets `/ping`, not `/api/ping`.

## Results

| Check | Result |
| --- | --- |
| `GET /` | 200, `index.html` from nginx |
| `GET /workflows/42` | 200, `index.html` from nginx |
| `GET /api/ping` | The server gets `GET /ping`, with `X-Forwarded-Prefix: /api` |
| Server stopped | `/api/ping` gives 502. `/` still gives 200. |
| Server started again | `/api/ping` gives 200, with no restart of Traefik |
| Start time | 9 s (`docker compose up -d --build`, images already pulled) |
| Traefik version | 3.8.1 |

## Notes

- The web client and the server have the same origin (`localhost:8082`). The browser makes no CORS request.
- File provider or Docker provider:
  - The Docker provider reads labels on the containers. It needs the Docker socket in the Traefik container.
    Access to the socket gives root access to the host.
  - Our containers are fixed, so the file provider is enough. It needs no socket.
  - Cost: a new service needs a line in `dynamic.yml`, not only a label.
- Strip `/api` or not: the spike removes it. Decision on 2026-12-08: keep `/api`, because the server serves its
  routes under `/api/v1` (pull request #72). The Compose stack does not use the `strip-api` middleware (#78).
  See `docs/technology-choices/proxy-decision-matrix.md`.
- The dashboard of Traefik is off (default). Do not turn it on with `insecure: true`.
- When a route has a longer rule, Traefik checks it first. So `/api` wins over `/` with no priority setting.
- The AI node (Python) does not need a route. Only the server calls it, on the internal network.
- Not tested: HTTPS (Let's Encrypt), the real Spring Boot server, the Kubernetes ingress (bonus SYS-K8S).

## Repeat

From `poc/infra/traefik`:

```sh
docker compose up -d --build
curl -i localhost:8082/workflows/42
curl localhost:8082/api/ping
docker compose down
```

## Sources

- Traefik, file provider: https://doc.traefik.io/traefik/providers/file/
- Traefik, routers and rules: https://doc.traefik.io/traefik/routing/routers/
- Traefik, StripPrefix middleware: https://doc.traefik.io/traefik/middlewares/http/stripprefix/
- Traefik, Docker provider and socket security: https://doc.traefik.io/traefik/providers/docker/
- whoami test server: https://hub.docker.com/r/traefik/whoami
- Spring Boot, context path: https://docs.spring.io/spring-boot/how-to/webserver.html
