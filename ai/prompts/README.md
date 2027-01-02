# Prompts

Each folder is one version of the prompts: `v1`, `v2`, and so on. The prompts of one folder go together.
The variable `AI_PROMPT_VERSION` selects the folder. The Ollama provider reads the file of the use case.

| File | Use case |
| --- | --- |
| `classify.txt` | `classify` |
| `summarize.txt` | `summarize` |

The provider puts the text of the request in place of `{input}`.
Do not change a folder after it is used. Add a new folder, add a line to the table below, then change `AI_PROMPT_VERSION`.
To go back to an earlier version, set `AI_PROMPT_VERSION` to its folder. The code does not change.

| Version | Date | Change |
| --- | --- | --- |
| `v1` | 2026-12-29 | First version. Same text as the prompts of the benchmark (`notebooks/prompts.py`, pull request #195). |
