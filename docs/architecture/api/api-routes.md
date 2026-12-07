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
