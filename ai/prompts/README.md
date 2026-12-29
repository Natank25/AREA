# Prompts

Each folder is one version of the prompts. Its name is the date of the version.
The variable `AI_PROMPT_VERSION` selects the folder. The Ollama provider reads the file of the use case.

| File | Use case |
| --- | --- |
| `classify.txt` | `classify` |
| `summarize.txt` | `summarize` |

The provider puts the text of the request in place of `{input}`.
Do not change a folder after it is used. Add a new folder, then change `AI_PROMPT_VERSION`.

| Version | Change |
| --- | --- |
| `2026-12-29` | First version. Same text as the prompts of the benchmark (`notebooks/prompts.py`, pull request #195). |
