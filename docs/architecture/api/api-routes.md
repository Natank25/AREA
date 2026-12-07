# AREA API routes

This document proposes the main HTTP routes needed by the AREA web and mobile
clients. The paths are a starting point for the API contract.

All application routes use the `/api/v1` prefix unless stated otherwise.
Authenticated routes require a signed-in user.

## System and catalogue

| Method | Route | Purpose | Access |
|---|---|---|---|
| `GET` | `/openapi` | Read the API description and available operations. | Public |
| `GET` | `/catalog` | List available services, triggers, reactions and their parameters. | Public |
| `GET` | `/health` | Check whether the API is healthy without exposing secrets. | Public |

## Accounts and authentication

| Method | Route | Purpose | Access |
|---|---|---|---|
| `POST` | `/auth/register` | Create an account with a username and password. | Public |
| `POST` | `/auth/confirm` | Confirm a newly registered account using its confirmation token. | Public |
| `POST` | `/auth/login` | Sign in with a username and password. | Public |
| `POST` | `/auth/logout` | Sign out or revoke the current session/token. | Authenticated |
| `GET` | `/auth/oidc/{provider}/login` | Start sign-in with an OIDC provider. | Public |
| `GET` | `/auth/oidc/{provider}/callback` | Complete the OIDC sign-in flow. | Provider callback |
| `GET` | `/me` | Get the current user's basic account information. | Authenticated |
## Service connections

Users need to connect services before workflows can use them. For OAuth
connections, the authorize and callback routes redirect through the provider.

| Method | Route | Purpose | Access |
|---|---|---|---|
| `GET` | `/connections` | List the current user's connected services and status. | Authenticated |
| `GET` | `/connections/{service}/authorize` | Start authorization for a service such as Google. | Authenticated |
| `GET` | `/connections/{service}/callback` | Complete the service authorization flow. | Provider callback |
| `DELETE` | `/connections/{service}` | Disconnect a service and remove its stored credentials. | Authenticated |

