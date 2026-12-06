#!/usr/bin/env python3
"""Create a GitHub-verified release commit and tag via the GitHub API.

Supports running commit creation and tag creation as separate steps so CI can
build from the newly created commit before publishing the release tag:
  - --mode commit: creates a GitHub-verified commit on the default branch via
    GraphQL `createCommitOnBranch` (using RELEASE_TOKEN), then fetches and
    checks out that commit locally so Gradle embeds the release commit SHA.
  - --mode tag: creates a lightweight tag via the REST API (using GITHUB_TOKEN
    so it does not re-trigger Release.yml) pointing to COMMIT_OID.
  - --mode both (default): performs commit, local checkout, and tag creation.
"""

import argparse
import base64
import json
import os
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

GRAPHQL_URL = "https://api.github.com/graphql"
CREATE_COMMIT_MUTATION = """
mutation CreateReleaseCommit($input: CreateCommitOnBranchInput!) {
  createCommitOnBranch(input: $input) {
    commit {
      oid
      url
    }
  }
}
"""


def api_request(url: str, token: str, payload: dict) -> dict:
    """Send an authenticated JSON POST request to GitHub and return parsed JSON."""
    req = urllib.request.Request(
        url,
        data=json.dumps(payload).encode("utf-8"),
        method="POST",
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/vnd.github+json",
            "Content-Type": "application/json",
            "X-GitHub-Api-Version": "2022-11-28",
            "User-Agent": "YagniLauncher-Release-Workflow",
        },
    )
    try:
        with urllib.request.urlopen(req) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        body = err.read().decode("utf-8", errors="replace")
        sys.exit(f"❌ GitHub API request to {url} failed (HTTP {err.code}):\n{body}")


def run_git(*args: str) -> subprocess.CompletedProcess[str]:
    """Run a git command in the current repository and return the result."""
    result = subprocess.run(["git", *args], text=True, capture_output=True)
    if result.returncode != 0:
        sys.exit(
            f"❌ git {' '.join(args)} failed (exit {result.returncode}):\n"
            f"{result.stderr.strip() or result.stdout.strip()}"
        )
    return result


def encode_file(path: Path) -> str:
    """Read a file as UTF-8 bytes and return its base64-encoded string."""
    return base64.b64encode(path.read_bytes()).decode("ascii")


def write_output(values: dict[str, str]) -> None:
    """Append key=value pairs to $GITHUB_OUTPUT if running in GitHub Actions."""
    output_path = os.environ.get("GITHUB_OUTPUT")
    if output_path:
        with open(output_path, "a", encoding="utf-8") as fh:
            for key, val in values.items():
                fh.write(f"{key}={val}\n")


def create_release_commit() -> str:
    """Create a verified bump commit on the default branch and check it out locally."""
    release_token = os.environ.get("RELEASE_TOKEN", "").strip()
    repo = os.environ["GITHUB_REPOSITORY"]
    expected_head = os.environ["GITHUB_SHA"]
    branch = os.environ["DEFAULT_BRANCH"]
    version_name = os.environ["VERSION_NAME"]
    version_code = os.environ["VERSION_CODE"]
    changelog_path = Path(os.environ["CHANGELOG_PATH"])
    gradle_path = Path("app/build.gradle.kts")

    if not release_token:
        sys.exit("❌ Missing RELEASE_TOKEN secret.")

    commit_resp = api_request(
        GRAPHQL_URL,
        release_token,
        {
            "query": CREATE_COMMIT_MUTATION,
            "variables": {
                "input": {
                    "branch": {
                        "repositoryNameWithOwner": repo,
                        "branchName": branch,
                    },
                    "expectedHeadOid": expected_head,
                    "message": {
                        "headline": f"Bump version to {version_name} ({version_code}) and add changelog",
                        "body": "[skip ci]",
                    },
                    "fileChanges": {
                        "additions": [
                            {
                                "path": gradle_path.as_posix(),
                                "contents": encode_file(gradle_path),
                            },
                            {
                                "path": changelog_path.as_posix(),
                                "contents": encode_file(changelog_path),
                            },
                        ]
                    },
                }
            },
        },
    )

    if commit_resp.get("errors"):
        sys.exit(
            "❌ GraphQL createCommitOnBranch failed:\n"
            + json.dumps(commit_resp["errors"], indent=2)
        )

    commit = commit_resp["data"]["createCommitOnBranch"]["commit"]
    commit_oid = commit["oid"]
    print(f"✅ Created verified commit {commit_oid[:9]} on {branch}: {commit['url']}")

    # Sync the local runner workspace to the newly created remote commit so
    # subsequent Gradle tasks (including AGP vcsInfo) see the exact release commit.
    run_git("fetch", "--no-tags", "origin", f"+{branch}:refs/remotes/origin/{branch}")
    run_git("checkout", "--force", commit_oid)

    head_sha = run_git("rev-parse", "HEAD").stdout.strip()
    if head_sha != commit_oid:
        sys.exit(f"❌ Expected local HEAD to be {commit_oid}, got {head_sha}")

    status = run_git("status", "--porcelain").stdout.strip()
    if status:
        sys.exit(f"❌ Expected clean working tree after checkout, got:\n{status}")

    print(f"✅ Checked out {commit_oid[:9]} cleanly in local workspace")
    write_output({"commit_oid": commit_oid})
    return commit_oid


def create_release_tag(commit_oid: str) -> None:
    """Create a lightweight release tag pointing to commit_oid via GITHUB_TOKEN."""
    github_token = os.environ.get("GITHUB_TOKEN", "").strip()
    repo = os.environ["GITHUB_REPOSITORY"]
    tag = os.environ["TAG"]

    if not github_token:
        sys.exit("❌ Missing GITHUB_TOKEN.")
    if not commit_oid:
        sys.exit("❌ Missing COMMIT_OID.")

    # Create lightweight tag via GITHUB_TOKEN so it inherits Verified status from the commit
    # and does not re-trigger `on: push: tags: ['v*']`.
    api_request(
        f"https://api.github.com/repos/{repo}/git/refs",
        github_token,
        {
            "ref": f"refs/tags/{tag}",
            "sha": commit_oid,
        },
    )
    print(f"✅ Created tag {tag} -> {commit_oid[:9]}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Create verified release commit and/or tag.")
    parser.add_argument(
        "--mode",
        choices=("commit", "tag", "both"),
        default="both",
        help="Action to perform: create+checkout commit, create tag, or both (default).",
    )
    args = parser.parse_args()

    if args.mode == "commit":
        create_release_commit()
    elif args.mode == "tag":
        create_release_tag(os.environ.get("COMMIT_OID", "").strip())
    else:
        commit_oid = create_release_commit()
        create_release_tag(commit_oid)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
