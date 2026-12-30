"""Shared Ollama and metric helpers for the benchmark notebooks."""

import csv
import json
import os
import platform
import re
import threading
import urllib.error
import urllib.request
from collections.abc import Callable
from datetime import UTC, datetime
from pathlib import Path
from typing import Any

import psutil

MODELS = (
	"deepseek-r1:8b",
	"granite3.3:8b",
	"mistral:7b",
	"qwen2.5:7b",
	"qwen2.5-coder:7b",
)

OLLAMA_HOST = os.environ.get("OLLAMA_HOST", "http://localhost:11434").rstrip("/")
NOTEBOOK_DIR = Path(__file__).resolve().parent
RUNS_DIR = NOTEBOOK_DIR / "runs"

CLASSIFICATION_SCHEMA = {
	"type": "object",
	"properties": {"category": {"type": "string", "enum": ["urgent", "normal"]}},
	"required": ["category"],
	"additionalProperties": False,
}
SUMMARY_SCHEMA = {
	"type": "object",
	"properties": {"summary": {"type": "string"}},
	"required": ["summary"],
	"additionalProperties": False,
}


def _request(path: str, payload: dict[str, Any] | None = None) -> dict[str, Any]:
	data = json.dumps(payload).encode() if payload is not None else None
	request = urllib.request.Request(
		f"{OLLAMA_HOST}{path}",
		data=data,
		headers={"Content-Type": "application/json"} if data is not None else {},
	)
	try:
		with urllib.request.urlopen(request, timeout=600) as response:
			return json.load(response)
	except (urllib.error.URLError, TimeoutError) as error:
		raise RuntimeError(f"Ollama request to {OLLAMA_HOST}{path} failed: {error}") from error


def check_models() -> list[tuple[str, dict[str, Any]]]:
	"""Return installed benchmark models and fail clearly if any are missing."""
	installed = _request("/api/tags").get("models", [])
	by_name = {model.get("name"): model for model in installed}
	missing = [name for name in MODELS if name not in by_name]
	if missing:
		raise RuntimeError(f"Missing Ollama models: {', '.join(missing)}. Install them with `ollama pull <model>`.")
	return [(name, by_name[name]) for name in MODELS]


def machine_info() -> dict[str, Any]:
	memory = psutil.virtual_memory()
	swap = psutil.swap_memory()
	version = _request("/api/version").get("version")
	return {
		"platform": platform.platform(),
		"logical_cpu_count": psutil.cpu_count(logical=True),
		"total_ram_bytes": memory.total,
		"total_swap_bytes": swap.total,
		"ollama_version": version,
	}


def load_examples(filename: str) -> list[dict[str, Any]]:
	"""Load a benchmark dataset stored next to the notebooks."""
	path = NOTEBOOK_DIR / "data" / filename
	with path.open(encoding="utf-8", newline="") as stream:
		rows = list(csv.DictReader(stream))
	for row in rows:
		for key, value in tuple(row.items()):
			if value == "":
				row.pop(key)
		if "risk_weight" in row:
			row["risk_weight"] = int(row["risk_weight"])
	return rows


def _parse_response(response: str, field: str, allowed: set[str] | None = None) -> tuple[str | None, bool, bool]:
	try:
		decoded = json.loads(response)
		valid_json = isinstance(decoded, dict)
	except json.JSONDecodeError:
		return None, False, False
	value = decoded.get(field) if valid_json else None
	valid_contract = valid_json and set(decoded) == {field} and isinstance(value, str) and bool(value.strip())
	if allowed is not None:
		valid_contract = valid_contract and value in allowed
	return (value if isinstance(value, str) else None), valid_json, valid_contract


def parse_classification(response: str, example: dict[str, str]) -> dict[str, Any]:
	predicted, valid_json, valid_contract = _parse_response(response, "category", {"urgent", "normal"})
	return {
		"id": example["id"],
		"expected": example["expected"],
		"predicted": predicted,
		"valid_json": valid_json,
		"valid_contract": valid_contract,
		"correct": valid_contract and predicted == example["expected"],
		"raw_response": response,
	}


def parse_summary(response: str, example: dict[str, str]) -> dict[str, Any]:
	summary, valid_json, valid_contract = _parse_response(response, "summary")
	summary = summary or ""
	reference = example["reference"]
	return {
		"id": example["id"],
		"reference": reference,
		"summary": summary,
		"valid_json": valid_json,
		"valid_contract": valid_contract,
		"rouge1_f1": _rouge_f1(summary, reference, _tokenize),
		"rouge_l_f1": _rouge_f1(summary, reference, _lcs_tokens),
		"raw_response": response,
	}


def _tokenize(text: str) -> list[str]:
	return re.findall(r"\w+", text.lower(), flags=re.UNICODE)


def _lcs_tokens(text: str) -> list[str]:
	return _tokenize(text)


def _rouge_f1(candidate: str, reference: str, tokenize: Callable[[str], list[str]]) -> float:
	candidate_tokens = tokenize(candidate)
	reference_tokens = tokenize(reference)
	if not candidate_tokens or not reference_tokens:
		return 0.0
	if tokenize is _lcs_tokens:
		previous = [0] * (len(reference_tokens) + 1)
		for token in candidate_tokens:
			current = [0]
			for index, ref_token in enumerate(reference_tokens, start=1):
				current.append(previous[index - 1] + 1 if token == ref_token else max(previous[index], current[-1]))
			previous = current
		overlap = previous[-1]
	else:
		from collections import Counter

		overlap = sum((Counter(candidate_tokens) & Counter(reference_tokens)).values())
	precision = overlap / len(candidate_tokens)
	recall = overlap / len(reference_tokens)
	return 2 * precision * recall / (precision + recall) if precision + recall else 0.0


def classification_metrics(results: list[dict[str, Any]]) -> dict[str, Any]:
	labels = ("urgent", "normal")
	per_class = {}
	for label in labels:
		tp = sum(r["valid_contract"] and r["predicted"] == label and r["expected"] == label for r in results)
		fp = sum(r["valid_contract"] and r["predicted"] == label and r["expected"] != label for r in results)
		fn = sum(r["expected"] == label and not (r["valid_contract"] and r["predicted"] == label) for r in results)
		precision = tp / (tp + fp) if tp + fp else 0.0
		recall = tp / (tp + fn) if tp + fn else 0.0
		per_class[label] = {
			"precision": precision,
			"recall": recall,
			"f1": 2 * precision * recall / (precision + recall) if precision + recall else 0.0,
		}
	tp = sum(r["expected"] == "urgent" and r["valid_contract"] and r["predicted"] == "urgent" for r in results)
	fp = sum(r["expected"] == "normal" and r["valid_contract"] and r["predicted"] == "urgent" for r in results)
	fn = sum(r["expected"] == "urgent" and not (r["valid_contract"] and r["predicted"] == "urgent") for r in results)
	tn = sum(r["expected"] == "normal" and r["valid_contract"] and r["predicted"] == "normal" for r in results)
	total = len(results)
	json_results = [r["valid_json"] for r in results if r["valid_json"] is not None]
	return {
		"accuracy": sum(r["correct"] for r in results) / total,
		"urgent_precision": per_class["urgent"]["precision"],
		"urgent_recall": per_class["urgent"]["recall"],
		"urgent_f1": per_class["urgent"]["f1"],
		"json_valid_rate": sum(json_results) / len(json_results) if json_results else None,
		"contract_valid_rate": sum(r["valid_contract"] for r in results) / total,
		"confusion_matrix": {"tp": tp, "fp": fp, "fn": fn, "tn": tn},
	}


def _model_memory(model: str) -> tuple[int | None, int | None]:
	for item in _request("/api/ps").get("models", []):
		if item.get("name") == model:
			return item.get("size"), item.get("size_vram")
	return None, None


def _sample_system(samples: dict[str, int], stop: threading.Event) -> None:
	processes = [
		process for process in psutil.process_iter(["name"]) if "ollama" in (process.info.get("name") or "").lower()
	]
	while not stop.is_set():
		for process in processes:
			try:
				rss = process.memory_info().rss
				samples.setdefault("rss_baseline", rss)
				samples["rss_peak"] = max(samples.get("rss_peak", rss), rss)
			except (psutil.NoSuchProcess, psutil.AccessDenied):
				continue
		samples["available_ram_min"] = min(
			samples.get("available_ram_min", psutil.virtual_memory().available),
			psutil.virtual_memory().available,
		)
		samples["swap_used_peak"] = max(samples.get("swap_used_peak", 0), psutil.swap_memory().used)
		stop.wait(0.2)


def run_model(
	model: str,
	examples: list[dict[str, str]],
	prompt_for: Callable[[dict[str, str]], str],
	parser: Callable[[str, dict[str, str]], dict[str, Any]],
) -> dict[str, Any]:
	started_at = datetime.now(UTC)
	samples: dict[str, int] = {}
	stop = threading.Event()
	sampler = threading.Thread(target=_sample_system, args=(samples, stop), daemon=True)
	sampler.start()
	results = []
	durations = []
	generation_ns = 0
	generation_tokens = 0
	load_duration_ns = 0
	try:
		for index, example in enumerate(examples):
			response = _request(
				"/api/generate",
				{
					"model": model,
					"prompt": prompt_for(example),
					"format": CLASSIFICATION_SCHEMA if "expected" in example else SUMMARY_SCHEMA,
					"stream": False,
					"think": False,
					"options": {"temperature": 0},
				},
			)
			result = parser(response.get("response", ""), example)
			result["wall_duration_seconds"] = response.get("total_duration", 0) / 1e9
			results.append(result)
			durations.append(result["wall_duration_seconds"])
			generation_ns += response.get("eval_duration", 0)
			generation_tokens += response.get("eval_count", 0)
			if index == 0:
				load_duration_ns = response.get("load_duration", 0)
	finally:
		stop.set()
		sampler.join()
	model_memory, vram_memory = _model_memory(model)
	rss_peak_delta = max(0, samples.get("rss_peak", 0) - samples.get("rss_baseline", 0))
	return {
		"model": model,
		"started_at_utc": started_at.isoformat(),
		"environment": machine_info(),
		"results": results,
		"latency_mean_seconds": sum(durations) / len(durations),
		"load_duration_seconds": load_duration_ns / 1e9,
		"generation_tokens_per_second": generation_tokens / (generation_ns / 1e9) if generation_ns else 0.0,
		"ollama_model_memory_bytes": model_memory,
		"ollama_model_vram_bytes": vram_memory,
		"ollama_process_rss_peak_delta_bytes": rss_peak_delta,
		"system_available_ram_min_bytes": samples.get("available_ram_min", psutil.virtual_memory().available),
		"system_swap_used_peak_bytes": samples.get("swap_used_peak", psutil.swap_memory().used),
	}


def unload_model(model: str) -> None:
	_request(
		"/api/generate",
		{"model": model, "prompt": "", "keep_alive": 0, "stream": False},
	)


def record_run(task: str, model: str, run: dict[str, Any]) -> Path:
	"""Write one dated, model-named JSON record for reproducible benchmark runs."""
	started_at = datetime.fromisoformat(run["started_at_utc"])
	date = started_at.strftime("%Y-%m-%dT%H%M%SZ")
	model_filename = re.sub(r"[^a-zA-Z0-9_.-]+", "-", model)
	output = RUNS_DIR / date / task / f"{model_filename}.json"
	output.parent.mkdir(parents=True, exist_ok=True)
	output.write_text(json.dumps(run, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
	return output
