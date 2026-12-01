# Architecture Choice: Modular Monolith with Separate Workers

**Decision:** one codebase and one image, started as three processes (`api`, `hook-worker`, `executor`) on a shared database.

## Decision matrix

Scores from 1 (worst) to 5 (best). Weights add up to 100 and favor the week-4 MVP, reproducible setup and failure isolation.

| Criterion | Weight | Plain monolith | Modular monolith + workers | Microservices |
|---|---|---|---|---|
| Time to MVP (4 weeks) | 20 | 5 | 4 | 2 |
| Reproducible Compose setup | 15 | 5 | 4 | 2 |
| Failure isolation (hook crash vs API) | 15 | 2 | 4 | 5 |
| Parallel work across members | 10 | 3 | 4 | 5 |
| Transactional consistency | 10 | 5 | 5 | 3 |
| Testing and OpenAPI contract tests | 10 | 5 | 5 | 3 |
| Connector extensibility (ENG-EXT) | 10 | 3 | 5 | 4 |
| Independent scaling | 10 | 2 | 4 | 5 |
| **Weighted score (out of 5)** | **100** | **3.85** | **4.30** | **3.45** |

Weighted score = sum of (weight x score) / 100. Modular monolith: (20x4 + 15x4 + 15x4 + 10x4 + 10x5 + 10x5 + 10x5 + 10x4) / 100 = 4.30.

Microservices win on isolation, parallel work and scaling but lose on time, setup and consistency. The plain monolith loses on isolation and scaling. The modular monolith scores 4 or more on every criterion.

## Justification

- **Operations matter more than splitting:** the subject stresses a product that runs on its own, survives its failures and can be handed over. Microservices add failure modes and handover cost.
- **Hooks are isolated:** the hook worker is its own process, so a crash or hang cannot take the API down, which a plain monolith cannot guarantee.
- **Realistic for the week-4 MVP:** one codebase and one pipeline make the end-to-end workflow achievable, where microservices would risk an unfinished flow.
- **Simple consistency:** all processes share one database, so transactions stay simple and no sagas are needed.
- **Clean abstractions:** the connector interface (`Service`, `Action`, `REAction`) keeps business logic isolated, and adding a service touches one module.
- **Parallel work still possible:** the OpenAPI contract separates client and server work, and modules separate server work.

## Accepted trade-offs

- Module boundaries rely on convention, mitigated by import-boundary checks in CI.
- No per-component scaling or stack, and a component can be extracted later if evidence requires it.
