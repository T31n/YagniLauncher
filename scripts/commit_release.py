#!/usr/bin/env python3
"""Create a GitHub-verified release commit and tag via the GitHub API.

Uses GitHub's GraphQL `createCommitOnBranch` mutation with RELEASE_TOKEN so the
commit is automatically signed ("Verified") by GitHub and atomically checked
against the expected branch HEAD (`expectedHeadOid`). Then creates the release
tag via the REST API using GITHUB_TOKEN so it does not re-trigger Release.yml.
"""

import base64
import json
import os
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


def main() -> int:
    release_token = os.environ.get("RELEASE_TOKEN", "").strip()
    github_token = os.environ.get("GITHUB_TOKEN", "").strip()
    repo = os.environ["GITHUB_REPOSITORY"]
    expected_head = os.environ["GITHUB_SHA"]
    branch = os.environ["DEFAULT_BRANCH"]
    version_name = os.environ["VERSION_NAME"]
    version_code = os.environ["VERSION_CODE"]
    tag = os.environ["TAG"]
    changelog_path = Path(os.environ["CHANGELOG_PATH"])
    gradle_path = Path("app/build.gradle.kts")

    if not release_token:
        sys.exit("❌ Missing RELEASE_TOKEN secret.")
    if not github_token:
        sys.exit("❌ Missing GITHUB_TOKEN.")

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

    write_output({"commit_oid": commit_oid})
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
