"""Writes the test build's status into a pull request's description.

The build workflow calls it when the app's build starts, succeeds or fails. It keeps one section,
"Test build", at the top of the description and replaces it on each call. What it is for and what
to do when it fails: docs/development.md#test-build-link.
"""

import argparse
import datetime
import json
import os
import subprocess
import sys

SECTION_START = "<!-- test-build:start -->"
SECTION_END = "<!-- test-build:end -->"
APK_NAME = "abendkasse-debug.apk"
SHORT_COMMIT_LENGTH = 7

BUILDING = "building"
READY = "ready"
FAILED = "failed"


def status_text(state: str, commit: str, run_url: str, apk_url: str, now: datetime.datetime) -> str:
    """The section's text for one state of the build."""
    short_commit = commit[:SHORT_COMMIT_LENGTH]
    if state == BUILDING:
        line = f"⏳ Building `{short_commit}` … ([run]({run_url}))"
    elif state == READY:
        built_at = f"{now.day} {now:%B %Y, %H:%M} UTC"
        line = f"✅ [**{APK_NAME}**]({apk_url}) from `{short_commit}`, built {built_at}"
    elif state == FAILED:
        line = f"❌ The build of `{short_commit}` failed. ([run]({run_url}))"
    else:
        raise ValueError(f"unknown state: {state}")
    return f"### Test build\n\n{line}"


def with_status(body: str, status: str) -> str:
    """The description with its test-build section replaced, or added at the top if it has none."""
    section = f"{SECTION_START}\n{status}\n{SECTION_END}"
    start = body.find(SECTION_START)
    end = body.find(SECTION_END)
    if start != -1 and end > start:
        return body[:start] + section + body[end + len(SECTION_END):]
    return f"{section}\n\n{body}"


def github_api(*arguments: str, input_json: dict | None = None) -> str:
    """Runs `gh api` with the workflow's token and returns its output."""
    completed = subprocess.run(
        ["gh", "api", *arguments],
        input=json.dumps(input_json) if input_json is not None else None,
        capture_output=True,
        text=True,
        check=True,
    )
    return completed.stdout


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("state", choices=[BUILDING, READY, FAILED])
    parser.add_argument("--pr", required=True, help="pull request number")
    parser.add_argument("--commit", required=True, help="the commit being built")
    parser.add_argument("--run-url", required=True, help="the workflow run's page")
    parser.add_argument("--apk-url", default="", help="the APK's download link, for 'ready'")
    arguments = parser.parse_args()

    pull_request_path = f"repos/{os.environ['GITHUB_REPOSITORY']}/pulls/{arguments.pr}"
    body = json.loads(github_api(pull_request_path)).get("body") or ""
    status = status_text(
        arguments.state, arguments.commit, arguments.run_url, arguments.apk_url,
        datetime.datetime.now(datetime.timezone.utc),
    )
    github_api("-X", "PATCH", pull_request_path, "--input", "-",
               input_json={"body": with_status(body, status)})
    return 0


if __name__ == "__main__":
    sys.exit(main())
