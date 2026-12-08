#!/usr/bin/env python3
"""Update the README.md Benchmarks table from Macrobenchmark JSON output.

By default, locates the most recently modified `*-benchmarkData.json` under
`benchmark-results/` or `baselineprofile/build/outputs/...` that contains both
startup benchmarks (partial single-test runs are skipped) and replaces the
content between `<!-- BENCHMARK:START -->` and `<!-- BENCHMARK:END -->` in
`README.md`.
"""

import argparse
import json
import sys
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parents[2]
START_MARKER = "<!-- BENCHMARK:START -->"
END_MARKER = "<!-- BENCHMARK:END -->"
NONE_BENCHMARK = "startupCompilationNone"
BASELINE_BENCHMARK = "startupCompilationBaselineProfiles"
REQUIRED_BENCHMARKS = frozenset({NONE_BENCHMARK, BASELINE_BENCHMARK})
TTID_METRIC = "timeToInitialDisplayMs"
TTFD_METRIC = "timeToFullDisplayMs"
DEFAULT_SEARCH_ROOTS = (
    REPO_ROOT / "benchmark-results",
    REPO_ROOT
    / "baselineprofile"
    / "build"
    / "outputs"
    / "connected_android_test_additional_output"
    / "benchmarkRelease"
    / "connected",
)


def has_required_benchmarks(path: Path) -> bool:
    """Return True if the JSON file contains every benchmark in REQUIRED_BENCHMARKS."""
    try:
        root = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError):
        return False
    benchmarks = root.get("benchmarks") if isinstance(root, dict) else None
    if not isinstance(benchmarks, list):
        return False
    names = {item.get("name") for item in benchmarks if isinstance(item, dict)}
    return REQUIRED_BENCHMARKS <= names


def find_latest_benchmark_json(search_roots: tuple[Path, ...]) -> Path:
    """Return the newest *-benchmarkData.json under search_roots with both startup benchmarks."""
    candidates = [
        path
        for root in search_roots
        if root.exists()
        for path in root.rglob("*-benchmarkData.json")
        if path.is_file()
    ]
    if not candidates:
        sys.exit(
            "No *-benchmarkData.json found in benchmark-results/ or "
            "baselineprofile/build/outputs/."
        )
    for path in sorted(candidates, key=lambda p: p.stat().st_mtime, reverse=True):
        if has_required_benchmarks(path):
            return path
    sys.exit(
        f"No *-benchmarkData.json containing both {NONE_BENCHMARK} and "
        f"{BASELINE_BENCHMARK} found in benchmark-results/ or "
        "baselineprofile/build/outputs/. Run the full StartupBenchmarks class."
    )


def find_benchmark_metrics(
    benchmarks: list[dict[str, Any]], name: str, source: Path
) -> tuple[int, dict[str, Any]]:
    """Return (repeat_iterations, metrics) for the named benchmark."""
    entry = next((item for item in benchmarks if item.get("name") == name), None)
    if entry is None:
        sys.exit(f"Missing benchmark '{name}' in {source}")

    iterations = entry.get("repeatIterations")
    repeat_iterations = int(iterations) if isinstance(iterations, (int, float)) else 0

    metrics = entry.get("metrics")
    if not isinstance(metrics, dict):
        sys.exit(f"Missing metrics for '{name}' in {source}")

    return repeat_iterations, metrics


def require_metric(
    metrics: dict[str, Any], metric_name: str, benchmark_name: str, source: Path
) -> dict[str, Any]:
    """Return the required metric dictionary or exit with an error."""
    metric = metrics.get(metric_name)
    if not isinstance(metric, dict):
        sys.exit(f"Missing {metric_name} for '{benchmark_name}' in {source}")
    return metric


def metric_float(metrics: dict[str, Any], key: str, source: Path) -> float:
    """Read a numeric metric field as float."""
    value = metrics.get(key)
    if not isinstance(value, (int, float)):
        sys.exit(f"Missing numeric '{key}' in {source}")
    return float(value)


def format_ms(value: float) -> str:
    return f"{value:.1f} ms"


def format_delta(none_val: float, base_val: float) -> str:
    diff = base_val - none_val
    pct = (diff / none_val) * 100.0 if none_val != 0.0 else 0.0
    sign = "−" if diff <= 0.0 else "+"
    return f"**{sign}{abs(diff):.1f} ms ({sign}{abs(pct):.1f}%)**"


def render_metric_table(
    none: dict[str, Any], baseline: dict[str, Any], source: Path
) -> list[str]:
    """Render a 4-column Markdown comparison table for a single timing metric."""
    none_min = metric_float(none, "minimum", source)
    none_med = metric_float(none, "median", source)
    none_max = metric_float(none, "maximum", source)
    base_min = metric_float(baseline, "minimum", source)
    base_med = metric_float(baseline, "median", source)
    base_max = metric_float(baseline, "maximum", source)

    return [
        "| Mode | Min | Median | Max |",
        "| :--- | :---: | :---: | :---: |",
        f"| No Baseline Profile (`CompilationMode.None()`) | {format_ms(none_min)} | **{format_ms(none_med)}** | {format_ms(none_max)} |",
        f"| With Baseline Profile (`CompilationMode.Partial(Require)`) | {format_ms(base_min)} | **{format_ms(base_med)}** | {format_ms(base_max)} |",
        f"| **Improvement** | {format_delta(none_min, base_min)} | {format_delta(none_med, base_med)} | {format_delta(none_max, base_max)} |",
    ]


def render_benchmark_block(json_path: Path) -> str:
    """Parse Macrobenchmark JSON and render the Markdown table block."""
    try:
        root = json.loads(json_path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as err:
        sys.exit(f"Failed to read {json_path}: {err}")

    if not isinstance(root, dict):
        sys.exit(f"Unexpected JSON format in {json_path}")

    context = root.get("context")
    build = context.get("build") if isinstance(context, dict) else None
    version = build.get("version") if isinstance(build, dict) else None
    sdk_raw = version.get("sdk") if isinstance(version, dict) else None
    sdk = int(sdk_raw) if isinstance(sdk_raw, (int, float)) else None

    raw_benchmarks = root.get("benchmarks")
    benchmarks = [
        item
        for item in (raw_benchmarks if isinstance(raw_benchmarks, list) else [])
        if isinstance(item, dict)
    ]

    iterations, none_metrics = find_benchmark_metrics(
        benchmarks, NONE_BENCHMARK, json_path
    )
    _, baseline_metrics = find_benchmark_metrics(
        benchmarks, BASELINE_BENCHMARK, json_path
    )

    none_ttid = require_metric(none_metrics, TTID_METRIC, NONE_BENCHMARK, json_path)
    base_ttid = require_metric(
        baseline_metrics, TTID_METRIC, BASELINE_BENCHMARK, json_path
    )

    none_ttfd = none_metrics.get(TTFD_METRIC)
    base_ttfd = baseline_metrics.get(TTFD_METRIC)
    has_ttfd = isinstance(none_ttfd, dict) and isinstance(base_ttfd, dict)
    if (isinstance(none_ttfd, dict)) != (isinstance(base_ttfd, dict)):
        print(
            f"Warning: {TTFD_METRIC} was only present in one benchmark in {json_path.name}; omitting TTFD table.",
            file=sys.stderr,
        )

    meta_parts: list[str] = []
    if not has_ttfd:
        meta_parts.append(f"`{TTID_METRIC}`")
    if iterations > 0:
        meta_parts.append(f"{iterations} iterations")
    if sdk is not None:
        meta_parts.append(f"Android API {sdk}")
    meta = ", ".join(meta_parts)
    header = f"Cold startup ({meta}):" if meta else "Cold startup:"

    lines = [START_MARKER, header, ""]
    if has_ttfd:
        lines.extend([f"**Time to Initial Display (`{TTID_METRIC}`)**", ""])
        lines.extend(render_metric_table(none_ttid, base_ttid, json_path))
        lines.extend(["", f"**Time to Full Display (`{TTFD_METRIC}`)**", ""])
        lines.extend(render_metric_table(none_ttfd, base_ttfd, json_path))
    else:
        lines.extend(render_metric_table(none_ttid, base_ttid, json_path))
    lines.append(END_MARKER)
    return "\n".join(lines)


def update_readme(readme_path: Path, block: str) -> None:
    """Replace the benchmark marker block in readme_path."""
    # newline="" disables newline translation so the file's existing line endings
    # (LF or CRLF) are preserved byte-for-byte outside the marker block.
    try:
        with readme_path.open(encoding="utf-8", newline="") as fh:
            readme = fh.read()
    except (OSError, UnicodeDecodeError) as err:
        sys.exit(f"Failed to read {readme_path}: {err}")
    newline = "\r\n" if "\r\n" in readme else "\n"

    start_idx = readme.find(START_MARKER)
    end_idx = (
        readme.find(END_MARKER, start_idx + len(START_MARKER))
        if start_idx != -1
        else -1
    )
    if start_idx == -1 or end_idx == -1:
        sys.exit(
            f"{readme_path} must contain {START_MARKER} and {END_MARKER} markers."
        )

    updated = (
        readme[:start_idx]
        + block.replace("\n", newline)
        + readme[end_idx + len(END_MARKER) :]
    )
    try:
        with readme_path.open("w", encoding="utf-8", newline="") as fh:
            fh.write(updated)
    except OSError as err:
        sys.exit(f"Failed to write {readme_path}: {err}")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Update README.md Benchmarks table from Macrobenchmark JSON output."
    )
    parser.add_argument(
        "--input",
        type=Path,
        help="Path to a *-benchmarkData.json file (defaults to latest in benchmark-results/ or baselineprofile/build/outputs/).",
    )
    parser.add_argument(
        "--readme",
        type=Path,
        default=REPO_ROOT / "README.md",
        help="Path to README.md (default: repository root README.md).",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Print the rendered benchmark block without modifying README.md.",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()
    json_path = args.input or find_latest_benchmark_json(DEFAULT_SEARCH_ROOTS)
    block = render_benchmark_block(json_path)

    if args.dry_run:
        print(block)
        return

    update_readme(args.readme, block)
    print(f"Updated {args.readme.name} from {json_path.name}")


if __name__ == "__main__":
    main()
