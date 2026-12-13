# Web client choice: React with Vite

**Decision:** React 19, TypeScript and Vite. React Flow for the workflow builder.
The web client is a single page app. It talks to the server only through the OpenAPI contract.

## Decision matrix

Scores from 1 (worst) to 5 (best). Weights add up to 100. The builder and the team skills weigh the most.

| Criterion | Weight | React | Vue | Svelte |
| --- | --- | --- | --- | --- |
| Workflow builder library | 20 | 5 | 4 | 4 |
| Team knowledge | 20 | 5 | 2 | 2 |
| Ecosystem (i18n, forms, tests) | 15 | 5 | 4 | 3 |
| Accessible components (WCAG AA) | 15 | 5 | 4 | 3 |
| Shared skills with the mobile client | 10 | 5 | 3 | 3 |
| Bundle size | 10 | 3 | 4 | 5 |
| Setup in the spike | 10 | 5 | 5 | 5 |
| **Weighted score (out of 5)** | **100** | **4.80** | **3.60** | **3.40** |

Weighted score = sum of (weight x score) / 100. React: (20x5 + 20x5 + 15x5 + 15x5 + 10x5 + 10x3 + 10x5) / 100 = 4.80.

## Evidence

- Spikes: `spikes/frontend/{react,vue,svelte}/SPIKE.md`. Code: `poc/web/`.
- The three apps built and showed `ping: ok` from a server on port 8080.
- Bundle (gzip): React 69 kB (153 kB with React Flow), Vue 25 kB, Svelte 14 kB.
- React Flow drew a trigger, a condition and a reaction in the React spike.
- Scores for the builder library of Vue and Svelte, the ecosystem and accessibility come from documentation, not from tests.

## Security

- The three frameworks escape displayed values by default. The risk is the escape hatches:
  `dangerouslySetInnerHTML` (React), `v-html` (Vue), `{@html}` (Svelte). A lint rule must forbid them.
- Workflow values use `{{ ... }}` key paths. The client shows them as text and never evaluates them.
- Dependency scanning applies to all three the same way (`npm audit` in CI).

## Accepted trade-offs

- React ships the largest bundle. To reduce it, load React Flow only on the builder page (not done yet).
- One member scored this matrix. The other members can add their own scores.
