#!/usr/bin/env python3
"""Prepare and validate release metadata for .github/workflows/Release.yml.

Supports two GitHub Actions triggers:
  - workflow_dispatch: validates inputs, updates app/build.gradle.kts and writes the
    Fastlane changelog (unless dry_run is enabled), and writes a preview summary.
  - push (tag): verifies the pushed tag matches app/build.gradle.kts, points to the
    default branch tip, and has a non-empty Fastlane changelog file.
"""

import difflib
import os
import re
import subprocess
import sys
from pathlib import Path

NAME_RE = re.compile(r"^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.]+)?$")
CODE_RE = re.compile(r"^[1-9][0-9]*$")
GRADLE_PATH = Path("app/build.gradle.kts")


def run_git(*args: str, check: bool = True) -> subprocess.CompletedProcess[str]:
    """Run a git command in the current repository."""
    return subprocess.run(["git", *args], text=True, capture_output=True, check=check)


def write_output(values: dict[str, str]) -> None:
    """Append key=value pairs to $GITHUB_OUTPUT."""
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as fh:
        for key, val in values.items():
            fh.write(f"{key}={val}\n")


def write_summary(markdown: str) -> None:
    """Append a Markdown section to $GITHUB_STEP_SUMMARY if configured."""
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary_path:
        with open(summary_path, "a", encoding="utf-8") as fh:
            fh.write(markdown + "\n")


def read_gradle_versions(gradle_text: str) -> tuple[int, str]:
    """Extract (versionCode, versionName) from app/build.gradle.kts."""
    code_match = re.search(r"versionCode\s*=\s*(\d+)", gradle_text)
    name_match = re.search(r'versionName\s*=\s*"([^"]+)"', gradle_text)
    if not code_match or not name_match:
        sys.exit("❌ Could not read versionName/versionCode from app/build.gradle.kts")
    return int(code_match.group(1)), name_match.group(1)


def verify_at_default_branch_tip(target_ref: str, target_label: str, default_branch: str) -> None:
    """Verify that target_ref points to the latest commit on origin/<default_branch>."""
    run_git("fetch", "--no-tags", "origin", f"{default_branch}:refs/remotes/origin/{default_branch}")
    target_sha = run_git("rev-parse", f"{target_ref}^{{commit}}").stdout.strip()
    branch_sha = run_git("rev-parse", f"origin/{default_branch}").stdout.strip()
    if target_sha != branch_sha:
        sys.exit(
            f"❌ {target_label} must point to the latest commit of {default_branch}\n"
            f"{target_label}: {target_sha}\n{default_branch} tip: {branch_sha}"
        )


def handle_workflow_dispatch(gradle_text: str, current_code: int, default_branch: str) -> None:
    """Validate workflow_dispatch inputs, write summary, and update files when not a dry run."""
    github_ref = os.environ.get("GITHUB_REF", "")
    if github_ref != f"refs/heads/{default_branch}":
        sys.exit(f"❌ workflow_dispatch must run on '{default_branch}' (got '{github_ref}')")

    verify_at_default_branch_tip("HEAD", "Checked-out commit", default_branch)

    version_name = os.environ.get("INPUT_VERSION_NAME", "").strip()
    version_code_str = os.environ.get("INPUT_VERSION_CODE", "").strip()
    raw_changelog = os.environ.get("INPUT_CHANGELOG", "")
    dry_run = os.environ.get("INPUT_DRY_RUN", "false").lower() == "true"

    if not dry_run and not os.environ.get("RELEASE_TOKEN", "").strip():
        sys.exit(
            "❌ Missing repository secret RELEASE_TOKEN. Add a fine-grained PAT with "
            "Contents (Read and write) on this repo under Settings → Secrets and variables → Actions."
        )

    if not NAME_RE.match(version_name):
        sys.exit(f"❌ Invalid version_name '{version_name}'. Expected e.g. 1.1.9 or 1.1.9-alpha")
    if not CODE_RE.match(version_code_str):
        sys.exit(f"❌ Invalid version_code '{version_code_str}'. Expected a positive integer")

    version_code = int(version_code_str)
    if version_code <= current_code:
        sys.exit(f"❌ version_code ({version_code}) must be greater than current ({current_code})")

    tag = f"v{version_name}"
    existing_remote_tag = run_git("ls-remote", "--tags", "origin", f"refs/tags/{tag}").stdout.strip()
    if existing_remote_tag or run_git("tag", "-l", tag).stdout.strip():
        sys.exit(f"❌ Tag '{tag}' already exists")

    changelog = raw_changelog.replace("\r\n", "\n").replace("\r", "\n").strip()
    if not changelog:
        sys.exit("❌ Changelog cannot be empty")

    updated_gradle = re.sub(r"(versionCode\s*=\s*)\d+", rf"\g<1>{version_code}", gradle_text, count=1)
    updated_gradle = re.sub(r'(versionName\s*=\s*")[^"]+(")', rf"\g<1>{version_name}\g<2>", updated_gradle, count=1)

    changelog_path = Path(f"fastlane/metadata/android/en-US/changelogs/{version_code}.txt")
    changelog_path.parent.mkdir(parents=True, exist_ok=True)

    diff = "\n".join(
        difflib.unified_diff(
            gradle_text.splitlines(),
            updated_gradle.splitlines(),
            fromfile="a/app/build.gradle.kts",
            tofile="b/app/build.gradle.kts",
            lineterm="",
        )
    )

    prerelease = "-" in version_name
    warning = (
        f"\n> ⚠️ Changelog is {len(changelog)} chars (Google Play limit is 500 chars).\n"
        if len(changelog) > 500
        else ""
    )

    mode_label = "Dry Run Preview (no changes committed or published)" if dry_run else "Release Preparation"
    write_summary(
        f"## {mode_label}\n\n"
        f"- **Tag:** `{tag}`\n"
        f"- **Version:** `{version_name}` (`{version_code}`)\n"
        f"- **Channel:** `{'Pre-release' if prerelease else 'Stable'}`\n"
        f"- **Changelog file:** `{changelog_path}` ({len(changelog)} chars)\n"
        f"{warning}\n"
        f"### `app/build.gradle.kts` diff\n```diff\n{diff}\n```\n\n"
        f"### Changelog\n```text\n{changelog}\n```\n"
    )

    if not dry_run:
        GRADLE_PATH.write_text(updated_gradle, encoding="utf-8")
        changelog_path.write_text(f"{changelog}\n", encoding="utf-8")
        print(f"✅ Prepared {tag} ({version_code}) in workspace")
    else:
        print(f"🔎 Dry run completed for {tag} ({version_code}); skipping build and publish")

    write_output({
        "version_name": version_name,
        "version_code": str(version_code),
        "tag": tag,
        "prerelease": "true" if prerelease else "false",
        "changelog_path": str(changelog_path),
        "dry_run": "true" if dry_run else "false",
    })


def handle_tag_push(current_code: int, current_name: str, default_branch: str) -> None:
    """Validate a pushed v* tag against app/build.gradle.kts, default branch tip, and Fastlane changelog."""
    tag = os.environ.get("GITHUB_REF_NAME", "")
    if not tag.startswith("v") or not NAME_RE.match(tag[1:]):
        sys.exit(f"❌ Tag '{tag}' must look like v1.1.1 (optionally with a -suffix)")

    clean_tag = tag[1:]
    if clean_tag != current_name:
        sys.exit(
            f"❌ Tag does not match versionName in build.gradle.kts\n"
            f"Tag: {clean_tag}\nVersion Name: {current_name}"
        )

    verify_at_default_branch_tip(os.environ["GITHUB_SHA"], "Tag commit", default_branch)

    changelog_path = Path(f"fastlane/metadata/android/en-US/changelogs/{current_code}.txt")
    if not changelog_path.is_file() or not changelog_path.read_text(encoding="utf-8").strip():
        sys.exit(f"❌ Missing or empty changelog file for versionCode: {changelog_path}")

    prerelease = "-" in current_name
    print(f"✅ {tag} matches versionName, points to {default_branch} tip, and has {changelog_path}")

    write_output({
        "version_name": current_name,
        "version_code": str(current_code),
        "tag": tag,
        "prerelease": "true" if prerelease else "false",
        "changelog_path": str(changelog_path),
        "dry_run": "false",
    })


def main() -> int:
    gradle_text = GRADLE_PATH.read_text(encoding="utf-8")
    current_code, current_name = read_gradle_versions(gradle_text)
    event_name = os.environ["EVENT_NAME"]
    default_branch = os.environ["DEFAULT_BRANCH"]

    if event_name == "workflow_dispatch":
        handle_workflow_dispatch(gradle_text, current_code, default_branch)
    else:
        handle_tag_push(current_code, current_name, default_branch)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
