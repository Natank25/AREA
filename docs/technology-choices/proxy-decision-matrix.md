# Web server and reverse proxy choice: nginx and Traefik

**Decision:** nginx serves the built web client. Traefik is the single entry point of the stack.
Traefik sends `/api` to the application server and all other paths to nginx.
The team took this decision at the meeting of 2026-12-07. This document gives the reasons and the evidence.

The stack has four containers: `proxy` (Traefik), `web` (nginx), `backend` (Spring Boot) and `db` (PostgreSQL).
The AI node (Python) will be a fifth container. Only the server calls it, so it has no public route.

## Decision 1: what serves the web client

The web client is a single page app. The build gives static files (`index.html` and `/assets/`).

Scores from 1 (worst) to 5 (best). Weights add up to 100.

| Criterion | Weight | nginx | Caddy* | Spring Boot serves the files* |
| --- | --- | --- | --- | --- |
| Client and server stay separate | 25 | 5 | 5 | 1 |
| Client-side routes and cache control | 20 | 5 | 4 | 3 |
| Security (not root, small attack surface) | 20 | 5 | 3 | 3 |
| Image size and build time | 10 | 4 | 4 | 2 |
| Team knowledge | 15 | 4 | 2 | 3 |
| Can serve the Android APK as a file | 10 | 5 | 5 | 4 |
| **Weighted score (out of 5)** | **100** | **4.75** | **3.85** | **2.50** |

\* Not tested in a spike. The scores come from documentation.

Weighted score = sum of (weight x score) / 100. nginx: (25x5 + 20x5 + 20x5 + 10x4 + 15x4 + 10x5) / 100 = 4.75.

- Spring Boot can serve the files, but then the client and the server ship together. The subject discourages
  frameworks that blur the boundary between client and server.
- The official Caddy image runs as root (checked: `docker run --rm caddy:latest id -u` gives `0`).
  nginx has an official image that runs as a normal user.

## Decision 2: what is the entry point of the stack

| Criterion | Weight | Traefik | nginx (also as proxy)* | Caddy* | No proxy (one port per container)* |
| --- | --- | --- | --- | --- | --- |
| Security (no Docker socket, few open ports) | 20 | 5 | 5 | 5 | 2 |
| Automatic HTTPS | 15 | 5 | 2 | 5 | 1 |
| Path to Kubernetes (bonus SYS-K8S) | 15 | 5 | 3 | 2 | 1 |
| Setup effort | 15 | 5 | 3 | 3 | 5 |
| Add a new service later | 10 | 4 | 4 | 4 | 2 |
| Team knowledge | 15 | 3 | 4 | 2 | 5 |
| Few containers, simple stack | 10 | 3 | 5 | 4 | 5 |
| **Weighted score (out of 5)** | **100** | **4.40** | **3.70** | **3.60** | **2.90** |

\* Not tested in a spike. The scores come from documentation.

Traefik: (20x5 + 15x5 + 15x5 + 15x5 + 10x4 + 15x3 + 10x3) / 100 = 4.40.

- No proxy: the browser calls two origins (web and server). The server must allow CORS, and both ports are open.
- Traefik is the default ingress controller of k3s. The same routing ideas apply if the team does the K8S bonus.
- The community Ingress NGINX controller for Kubernetes was retired in March 2026. This explains the score 3 for nginx.
- nginx alone can also do the proxy work. It is the strongest alternative (see "Accepted trade-offs").

## Evidence

- Spikes: `spikes/infra/nginx/SPIKE.md` and `spikes/infra/traefik/SPIKE.md`. Code: `poc/infra/`.
- nginx served the React spike. `/workflows/42` gave `index.html` (200). A missing asset gave 404.
  Assets had a one-year cache. `index.html` had `no-cache`. nginx ran as user 101. Image size: 91.8 MB.
- Traefik sent `/api/ping` to a test server as `/ping`, and all other paths to nginx.
  Only Traefik published a port. With the server stopped, `/api` gave 502 and the web client still worked.
- Not tested: Caddy, nginx as a proxy, HTTPS. These scores come from documentation, not from tests.

## Security

- Traefik reads its routes from a file. It has no access to the Docker socket. Access to the socket gives root
  access to the host.
- The Traefik dashboard stays off. Never turn it on with `insecure: true`.
- Only the proxy publishes a port. The server, the database and the AI node are on the internal network only.
- nginx runs as a normal user and hides its version (`server_tokens off`).
- To do: security headers (CSP, `X-Content-Type-Options`) and HTTPS on the proxy.

## Accepted trade-offs

- One more container than "nginx does everything". We accept it for automatic HTTPS and the path to Kubernetes.
- With the file provider, a new service needs a line in `dynamic.yml`. Docker labels would avoid it, but they need
  the Docker socket.
- Decision on `/api` (2026-12-08): Traefik keeps the `/api` prefix. The server serves its routes under `/api/v1`
  (pull request #72). The spike removed `/api` with a `stripPrefix` middleware. The Compose stack does not use it (#78).
  - Why: the paths in the OpenAPI description are the same as the paths that the browser calls.
  - Cost: the server must know its prefix. A change of prefix needs a change in the server.
- One member scored these matrices. The other members can add their own scores.

## Sources

Spikes and tests:
- `spikes/infra/nginx/SPIKE.md`, `spikes/infra/traefik/SPIKE.md`.

nginx:
- `try_files`: https://nginx.org/en/docs/http/ngx_http_core_module.html#try_files
- `add_header`: https://nginx.org/en/docs/http/ngx_http_headers_module.html#add_header
- Reverse proxy (`proxy_pass`): https://nginx.org/en/docs/http/ngx_http_proxy_module.html
- Unprivileged image: https://hub.docker.com/r/nginxinc/nginx-unprivileged
- HTTPS with Let's Encrypt (Certbot, manual setup): https://certbot.eff.org/

Traefik:
- File provider: https://doc.traefik.io/traefik/providers/file/
- Docker provider and the Docker socket: https://doc.traefik.io/traefik/providers/docker/
- Automatic HTTPS (ACME): https://doc.traefik.io/traefik/https/acme/
- Default ingress of k3s: https://docs.k3s.io/networking/networking-services

Caddy:
- Automatic HTTPS: https://caddyserver.com/docs/automatic-https
- `try_files`: https://caddyserver.com/docs/caddyfile/directives/try_files
- `reverse_proxy`: https://caddyserver.com/docs/caddyfile/directives/reverse_proxy
- Official image: https://hub.docker.com/_/caddy

Spring Boot and browser:
- Static content in Spring Boot: https://docs.spring.io/spring-boot/reference/web/servlet.html
- CORS: https://developer.mozilla.org/en-US/docs/Web/HTTP/CORS

Kubernetes:
- Ingress NGINX retirement: https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/
