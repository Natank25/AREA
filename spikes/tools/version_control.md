# Version control platform selection

## Context

AREA needs a shared repository, reviewed contributions, automated checks, and a place
to plan work linked to code. The meeting notes specifically identify GitHub Projects'
integration with the GitHub repository as a reason to use it.

## Comparison

| Criterion | GitHub | Bitbucket Cloud | GitLab |
| --- | --- | --- | --- |
| Git repositories and collaboration | Repository hosting, pull requests, reviews, and branch rules | Repository hosting, pull requests, and merge checks | Repository hosting, merge requests, reviews, and approval rules |
| Work planning | Issues and GitHub Projects, with table, board, and roadmap views linked to issues and pull requests | Issues and pull requests; deeper planning and agile boards are commonly provided through Jira | Issues, labels, milestones, iterations, and issue boards |
| CI/CD | GitHub Actions, defined in the repository | Bitbucket Pipelines, defined in `bitbucket-pipelines.yml` | Built-in GitLab CI/CD, defined in `.gitlab-ci.yml` |
| Connected tool ecosystem | Direct integration between repository, issues, pull requests, Projects, and Actions | Particularly convenient when the team already uses Jira and other Atlassian tools | Broad integrated DevOps toolset, with GitLab.com and self-managed deployments |
| Main trade-off for AREA | Projects and code live together; one integrated workflow to learn | Strong fit for Jira-centric teams, but planning may span Bitbucket and Jira | Integrated planning and CI/CD, but introduces a different platform from the one already selected by the team |

Features and availability can depend on the product plan and hosting option; this
comparison intentionally avoids plan-specific limits.

## Decision: GitHub

Choose **GitHub** for this project:

- The meeting notes already favor GitHub Projects because work items can link directly
  to the repository and code changes.
- Issues, pull requests, Projects, and GitHub Actions provide a coherent workflow for
  planning, reviewing, and validating work without introducing a second planning tool.
- Bitbucket is a strong alternative for a team already centered on Jira, but that is
  not the workflow recorded for AREA.
- GitLab is a credible all-in-one alternative, including self-managed hosting, but
  switching to it would not provide a clear advantage for this team's chosen GitHub
  Projects workflow.
