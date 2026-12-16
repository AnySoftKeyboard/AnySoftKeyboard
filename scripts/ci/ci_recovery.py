#!/usr/bin/env python3
"""Orchestration helpers for post-merge CI recovery workflows."""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Any, Callable, Dict, List, Optional, Sequence, Tuple

_SCRIPTS_DIR = str(Path(__file__).resolve().parent.parent)
if _SCRIPTS_DIR not in sys.path:
    sys.path.insert(0, _SCRIPTS_DIR)

import modules_sharder  # noqa: E402

MAINTAINER_USER = "menny"
MAINTAINER_TEAM = "AnySoftKeyboard/maintainers"
ANDROID_CHANGED_RE = re.compile(
    r"^(ime/|api/|addons/|buildSrc/|gradle/|junit-sharding/|.*\.gradle)"
)
TEMP_UNTRACKED_SUFFIXES = (".log", ".tmp", ".bak", ".hprof")
_AUTH_ARG_RE = re.compile(
    r"((?:extraheader|authorization)\s*[:=]\s*)(.+)", re.IGNORECASE
)
_URL_CRED_RE = re.compile(r"(https?://)([^/@\s]+)@")
_SCRUB_GITHUB_TOKENS_ENV: Dict[str, Optional[str]] = {
    "GH_TOKEN": None,
    "GITHUB_TOKEN": None,
    "GH_USER": None,
}


class CommandError(RuntimeError):
    """Raised when a subprocess invocation fails."""


def _redact_cmd_arg(arg: str) -> str:
    redacted = _AUTH_ARG_RE.sub(r"\1<REDACTED>", arg)
    return _URL_CRED_RE.sub(r"\1<REDACTED>@", redacted)


def _format_redacted_cmd(cmd: Sequence[str]) -> str:
    return " ".join(_redact_cmd_arg(part) for part in cmd)


def _default_run(
    cmd: Sequence[str],
    *,
    capture: bool = True,
    check: bool = True,
    env: Optional[Dict[str, Optional[str]]] = None,
) -> subprocess.CompletedProcess:
    merged_env = os.environ.copy()
    if env:
        for key, value in env.items():
            if value is None:
                merged_env.pop(key, None)
            else:
                merged_env[key] = value
    proc = subprocess.run(
        list(cmd),
        text=True,
        capture_output=capture,
        env=merged_env,
        check=False,
    )
    if check and proc.returncode != 0:
        detail = proc.stderr.strip() if proc.stderr else f"exit code {proc.returncode}"
        raise CommandError(f"Command {_format_redacted_cmd(cmd)} failed: {detail}")
    return proc


Runner = Callable[..., subprocess.CompletedProcess]


def _run_git_no_hooks(
    git_args: Sequence[str],
    *,
    runner: Runner = _default_run,
    capture: bool = True,
    check: bool = True,
    env: Optional[Dict[str, Optional[str]]] = None,
) -> subprocess.CompletedProcess:
    merged_env: Dict[str, Optional[str]] = dict(_SCRUB_GITHUB_TOKENS_ENV)
    if env:
        merged_env.update(env)
    return runner(
        ["git", "-c", "core.hooksPath=/dev/null", *git_args],
        capture=capture,
        check=check,
        env=merged_env,
    )


def _gh_api_json(
    endpoint: str, *, runner: Runner = _default_run
) -> object:
    proc = runner(["gh", "api", endpoint], capture=True, check=True)
    return json.loads(proc.stdout or "null")


def _push_branch_ephemeral(
    branch: str,
    *,
    token: str,
    username: str = "",
    runner: Runner = _default_run,
) -> None:
    if not token:
        raise CommandError("GH_TOKEN is required to push recovery branches.")
    push_user = username or os.environ.get("GH_USER") or "x-access-token"
    with tempfile.TemporaryDirectory(prefix="ci-git-askpass-") as tmp_dir:
        askpass_path = Path(tmp_dir) / "askpass.sh"
        askpass_path.write_text(
            "#!/bin/sh\n"
            "case \"$1\" in\n"
            "  *Username*|*username*) printf '%s\\n' \"${CI_GIT_PUSH_USER}\" ;;\n"
            "  *) printf '%s\\n' \"${CI_GIT_PUSH_TOKEN}\" ;;\n"
            "esac\n",
            encoding="utf-8",
        )
        os.chmod(askpass_path, 0o700)
        _run_git_no_hooks(
            [
                "-c",
                "credential.helper=",
                "push",
                "--force-with-lease",
                "origin",
                branch,
            ],
            runner=runner,
            capture=True,
            check=True,
            env={
                "GIT_ASKPASS": str(askpass_path),
                "GIT_TERMINAL_PROMPT": "0",
                "CI_GIT_PUSH_USER": push_user,
                "CI_GIT_PUSH_TOKEN": token,
            },
        )


def _create_issue(
    *,
    repo: str,
    title: str,
    body: str,
    labels: str,
    runner: Runner = _default_run,
) -> None:
    runner(
        [
            "gh",
            "issue",
            "create",
            "--repo",
            repo,
            "--title",
            title,
            "--label",
            labels,
            "--assignee",
            MAINTAINER_USER,
            "--body",
            body,
        ],
        capture=True,
        check=True,
    )


def _create_pr(
    *,
    repo: str,
    head: str,
    title: str,
    body: str,
    labels: str,
    runner: Runner = _default_run,
) -> None:
    runner(
        [
            "gh",
            "pr",
            "create",
            "--repo",
            repo,
            "--base",
            "main",
            "--head",
            head,
            "--title",
            title,
            "--body",
            body,
            "--label",
            labels,
            "--reviewer",
            MAINTAINER_TEAM,
            "--assignee",
            MAINTAINER_USER,
        ],
        capture=True,
        check=True,
    )


def _orig_pr_and_failed_jobs(
    repo: str, sha: str, run_id: str, *, runner: Runner = _default_run
) -> tuple[str, str]:
    orig_pr_url = ""
    try:
        pulls = _gh_api_json(f"repos/{repo}/commits/{sha}/pulls", runner=runner)
        if isinstance(pulls, list) and pulls:
            orig_pr_url = str(pulls[0].get("html_url") or "")
    except Exception:
        orig_pr_url = ""

    failed_jobs_md = ""
    try:
        jobs_payload = _gh_api_json(
            f"repos/{repo}/actions/runs/{run_id}/jobs?per_page=100", runner=runner
        )
        if isinstance(jobs_payload, dict):
            lines = [
                f"- [{job.get('name')}]({job.get('html_url')})"
                for job in jobs_payload.get("jobs", [])
                if job.get("conclusion") in ("failure", "timed_out")
            ]
            failed_jobs_md = "\n".join(lines)
    except Exception:
        failed_jobs_md = ""

    return orig_pr_url or sha, failed_jobs_md or "See workflow run"


def _find_open_revert_pr_url(
    repo: str, short_sha: str, *, runner: Runner = _default_run
) -> str:
    try:
        proc = runner(
            [
                "gh",
                "pr",
                "list",
                "--repo",
                repo,
                "--state",
                "open",
                "--head",
                f"bot-pr/ci-revert-{short_sha}",
                "--json",
                "url",
                "--jq",
                ".[0].url // \"\"",
            ],
            capture=True,
            check=True,
        )
        return proc.stdout.strip()
    except Exception:
        return ""


def write_github_outputs(
    outputs: Dict[str, str], github_output: Optional[Path]
) -> None:
    lines: List[str] = []
    for key, value in outputs.items():
        if "\n" in value:
            delimiter = f"EOF_{key.upper()}"
            lines.append(f"{key}<<{delimiter}\n{value}\n{delimiter}")
        else:
            lines.append(f"{key}={value}")
    rendered = "\n".join(lines) + "\n"
    if github_output is not None:
        with github_output.open("a", encoding="utf-8") as fh:
            fh.write(rendered)
    else:
        sys.stdout.write(rendered)


def cmd_triage(args: argparse.Namespace, *, runner: Runner = _default_run) -> int:
    short_sha = args.head_sha[:7]
    outputs: Dict[str, str] = {
        "run_id": args.run_id,
        "run_url": args.run_url,
        "failing_sha": args.head_sha,
        "short_sha": short_sha,
    }

    if args.run_attempt == 1:
        runner(
            [
                "gh",
                "api",
                "-X",
                "POST",
                f"repos/{args.repo}/actions/runs/{args.run_id}/rerun-failed-jobs",
            ],
            capture=True,
            check=True,
        )
        outputs["action"] = "retried"
        write_github_outputs(outputs, args.github_output)
        return 0

    commit_json = _gh_api_json(
        f"repos/{args.repo}/commits/{args.head_sha}", runner=runner
    )
    assert isinstance(commit_json, dict)
    commit_info = commit_json.get("commit", {})
    commit_subject = (str(commit_info.get("message") or "").splitlines() or [""])[0]
    commit_author = str(commit_info.get("author", {}).get("email") or "")

    assoc_refs: List[str] = []
    try:
        pulls = _gh_api_json(
            f"repos/{args.repo}/commits/{args.head_sha}/pulls", runner=runner
        )
        if isinstance(pulls, list):
            assoc_refs = [str(p.get("head", {}).get("ref") or "") for p in pulls]
    except Exception:
        assoc_refs = []

    outputs["commit_subject"] = commit_subject

    is_recovery_commit = commit_subject.startswith('Revert "') or any(
        ref.startswith(("bot-pr/ci-revert-", "bot-pr/ci-fix-forward-"))
        for ref in assoc_refs
    )
    if is_recovery_commit:
        body = (
            f"@{MAINTAINER_TEAM} Automated post-merge recovery halted because the failing commit "
            f"`{args.head_sha}` appears to be a revert or automated recovery commit.\n\n"
            f"- **Commit**: `{args.head_sha}` (`{commit_subject}`, author: `{commit_author}`)\n"
            f"- **Associated PR branch(es)**: `{','.join(assoc_refs) or 'none'}`\n"
            f"- **Failed Run**: {args.run_url} (attempt {args.run_attempt})\n\n"
            "Please investigate manually."
        )
        _create_issue(
            repo=args.repo,
            title=f"[CI Recovery Halted] Post-merge failure on recovery commit {short_sha}",
            body=body,
            labels="ci-failure,post-merge,needs-human",
            runner=runner,
        )
        outputs["action"] = "loop_halted"
        write_github_outputs(outputs, args.github_output)
        return 0

    revert_branch = f"bot-pr/ci-revert-{short_sha}"
    fix_branch = f"bot-pr/ci-fix-forward-{short_sha}"

    existing_revert = runner(
        [
            "gh",
            "pr",
            "list",
            "--repo",
            args.repo,
            "--state",
            "open",
            "--head",
            revert_branch,
            "--json",
            "number",
            "--jq",
            "length",
        ],
        capture=True,
        check=True,
    ).stdout.strip()
    existing_fix = runner(
        [
            "gh",
            "pr",
            "list",
            "--repo",
            args.repo,
            "--state",
            "open",
            "--head",
            fix_branch,
            "--json",
            "number",
            "--jq",
            "length",
        ],
        capture=True,
        check=True,
    ).stdout.strip()

    skip_revert = int(existing_revert or "0") > 0
    skip_fix = int(existing_fix or "0") > 0

    parents = commit_json.get("parents") or []
    parent_sha = str(parents[0].get("sha") or "") if parents else ""
    if parent_sha and not skip_revert:
        try:
            runs_payload = _gh_api_json(
                f"repos/{args.repo}/actions/workflows/ci-post-merge.yml/runs"
                f"?head_sha={parent_sha}&branch=main&event=push&per_page=5",
                runner=runner,
            )
            if isinstance(runs_payload, dict):
                runs = runs_payload.get("workflow_runs") or []
                if runs and runs[0].get("conclusion") == "failure":
                    skip_revert = True
        except Exception:
            pass

    if not skip_revert:
        try:
            jobs_payload = _gh_api_json(
                f"repos/{args.repo}/actions/runs/{args.run_id}/jobs?per_page=100",
                runner=runner,
            )
            if isinstance(jobs_payload, dict):
                jobs = jobs_payload.get("jobs") or []
                all_green_ok = any(
                    job.get("name") == "post-merge-all-green"
                    and job.get("conclusion") == "success"
                    for job in jobs
                )
                failed_jobs = [
                    job
                    for job in jobs
                    if job.get("conclusion") in ("failure", "timed_out")
                ]
                if (
                    all_green_ok
                    and failed_jobs
                    and all(job.get("name") == "deploy-request" for job in failed_jobs)
                ):
                    skip_revert = True
        except Exception:
            pass

    outputs["skip_revert"] = "true" if skip_revert else "false"
    outputs["skip_fix_forward"] = "true" if skip_fix else "false"
    outputs["action"] = "recover"
    write_github_outputs(outputs, args.github_output)
    return 0


def cmd_publish_revert(
    args: argparse.Namespace, *, runner: Runner = _default_run
) -> int:
    token = os.environ.get("GH_TOKEN", "")
    _push_branch_ephemeral(args.revert_branch, token=token, runner=runner)
    orig_pr_url, failed_jobs = _orig_pr_and_failed_jobs(
        args.repo, args.failing_sha, args.run_id, runner=runner
    )

    labels = "ci-revert,post-merge"
    extra_note = ""
    if args.agent_resolved:
        labels = "ci-revert,post-merge,agent-resolved-revert"
        extra_note = (
            "\n\n> **Note**: `git revert` encountered merge conflicts that were resolved by "
            "Gemini CLI Agent. Please review carefully before approving."
        )
        if args.details:
            extra_note += f"\n\n{args.details}"

    pr_body = (
        f"Automated revert of `{args.failing_sha}` (`{args.commit_subject}`) following a "
        f"post-merge CI failure on `main`.\n\n"
        f"- **Failed Run**: {args.run_url}\n"
        f"- **Original PR / Commit**: {orig_pr_url}\n"
        f"- **Failed Jobs**:\n{failed_jobs}"
        f"{extra_note}\n\n"
        "This PR is opened for maintainer review and approval and is never auto-merged."
    )
    _create_pr(
        repo=args.repo,
        head=args.revert_branch,
        title=f'Revert "{args.commit_subject}" (post-merge CI failure)',
        body=pr_body,
        labels=labels,
        runner=runner,
    )
    return 0


def cmd_dispatch_intelligent_revert(
    args: argparse.Namespace, *, runner: Runner = _default_run
) -> int:
    try:
        runner(
            [
                "gh",
                "workflow",
                "run",
                "ci-intelligent-revert.yml",
                "--repo",
                args.repo,
                "-f",
                f"failing_sha={args.failing_sha}",
                "-f",
                f"short_sha={args.short_sha}",
                "-f",
                f"commit_subject={args.commit_subject}",
                "-f",
                f"run_id={args.run_id}",
                "-f",
                f"run_url={args.run_url}",
            ],
            capture=True,
            check=True,
        )
        return 0
    except Exception as exc:
        body = (
            f"@{MAINTAINER_TEAM} Post-merge CI failed on `main` for commit `{args.failing_sha}` "
            f"(`{args.commit_subject}`), `git revert` hit merge conflicts, and dispatching "
            f"`ci-intelligent-revert.yml` failed: `{exc}`.\n\n"
            f"- **Failed Run**: {args.run_url} (run `{args.run_id}`)\n"
        )
        _create_issue(
            repo=args.repo,
            title=f"[CI Recovery] Revert conflict for {args.short_sha}: {args.commit_subject}",
            body=body,
            labels="ci-failure,revert-conflict,post-merge",
            runner=runner,
        )
        return 0


def _load_result_json(
    result_file: Path,
) -> Tuple[Optional[Dict[str, Any]], Optional[str]]:
    """Load an agent JSON object from disk, returning (data, error_message)."""
    if not result_file.is_file():
        return None, None
    try:
        data = json.loads(result_file.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        return None, f"Failed to read/parse `{result_file}`: {exc}"
    if not isinstance(data, dict):
        return (
            None,
            f"Invalid JSON structure in `{result_file}`: expected object, got {type(data).__name__}.",
        )
    return data, None


def _sanitize_title_fragment(
    text: str, *, fallback: str = "Automated recovery update", max_len: int = 120
) -> str:
    """Return a single-line, length-bounded title suffix from untrusted text."""
    first_line = next((line.strip() for line in text.splitlines() if line.strip()), "")
    cleaned = " ".join(first_line.split())
    return (cleaned or fallback)[:max_len]


def _cleanup_recovery_workdir() -> None:
    shutil.rmtree(Path(".ci-recovery"), ignore_errors=True)


def cmd_handle_intelligent_revert(
    args: argparse.Namespace, *, runner: Runner = _default_run
) -> int:
    _run_git_no_hooks(["checkout", "--", ".gemini"], runner=runner, check=False)
    status = "failed"
    details = "No .ci-recovery/revert_result.json produced (or agent exited early)."
    data, parse_err = _load_result_json(args.result_file)
    _cleanup_recovery_workdir()
    if parse_err is not None:
        details = parse_err
    elif data is not None:
        status = str(data.get("status") or "failed")
        details = str(data.get("details") or "")

    unmerged = _run_git_no_hooks(
        ["diff", "--name-only", "--diff-filter=U"], runner=runner, check=True
    ).stdout.strip()
    ahead_out = _run_git_no_hooks(
        ["rev-list", "--count", "origin/main..HEAD"], runner=runner, check=True
    ).stdout.strip()
    ahead_count = int(ahead_out or "0")

    if status == "resolved" and not unmerged and ahead_count > 0:
        args.agent_resolved = True
        args.details = details
        return cmd_publish_revert(args, runner=runner)

    issue_body = (
        f"@{MAINTAINER_TEAM} Post-merge CI failed on `main` for commit `{args.failing_sha}`, "
        "and automated conflict resolution could not safely complete the revert.\n\n"
        f"- **Failing Commit**: `{args.failing_sha}` (`{args.commit_subject}`)\n"
        f"- **Failed Run**: {args.run_url} (run `{args.run_id}`)\n"
        f"- **Agent Details**:\n{details}\n"
    )
    _create_issue(
        repo=args.repo,
        title=f"[CI Recovery] Revert conflict for {args.short_sha}: {args.commit_subject}",
        body=issue_body,
        labels="ci-failure,revert-conflict,post-merge",
        runner=runner,
    )
    return 0


def _stage_fix_forward_changes(*, runner: Runner = _default_run) -> bool:
    _run_git_no_hooks(["checkout", "--", ".gemini"], runner=runner, check=False)
    _run_git_no_hooks(["add", "-u"], runner=runner, check=True)
    untracked = _run_git_no_hooks(
        ["ls-files", "--others", "--exclude-standard"],
        runner=runner,
        check=True,
    ).stdout.splitlines()
    for path in untracked:
        if not path:
            continue
        if (
            path.startswith(".")
            or path.startswith("collected_reports/")
            or path.endswith(TEMP_UNTRACKED_SUFFIXES)
        ):
            continue
        _run_git_no_hooks(["add", "--", path], runner=runner, check=True)

    diff_check = _run_git_no_hooks(["diff", "--cached", "--quiet"], runner=runner, check=False)
    return diff_check.returncode != 0


def _android_unit_test_compile_tasks(root: Optional[Path] = None) -> List[str]:
    repo_root = root or Path(os.getcwd())
    return modules_sharder.collect_unit_test_compile_tasks(str(repo_root))


def _run_deterministic_verification(*, runner: Runner = _default_run) -> Optional[str]:
    saved_tokens = {
        key: os.environ.pop(key)
        for key in ("GH_TOKEN", "GITHUB_TOKEN")
        if key in os.environ
    }
    try:
        fmt = runner(["bazel", "run", "//tools:format.check"], capture=True, check=False)
        if fmt.returncode != 0:
            auto_fmt = runner(["bazel", "run", "//:format"], capture=True, check=False)
            if auto_fmt.returncode != 0:
                return "bazel run //:format failed"
            _run_git_no_hooks(["add", "-u"], runner=runner, check=True)
            recheck = runner(
                ["bazel", "run", "//tools:format.check"], capture=True, check=False
            )
            if recheck.returncode != 0:
                return "bazel run //tools:format.check failed after formatting"

        for cmd, label in (
            (
                ["bazel", "test", "--config=ci_pr", "--build_tests_only", "//..."],
                "bazel test --config=ci_pr",
            ),
            (
                [
                    "bazel",
                    "run",
                    "@multitool//tools/actionlint:cwd",
                    "--",
                    "-config-file",
                    f"{os.getcwd()}/.github/actionlint.yaml",
                ],
                "actionlint",
            ),
            (
                ["bazel", "run", "//js/checkers", "--", "--root_dir", os.getcwd()],
                "js/checkers",
            ),
        ):
            proc = runner(cmd, capture=True, check=False)
            if proc.returncode != 0:
                return f"{label} failed"

        staged_files = _run_git_no_hooks(
            ["diff", "--cached", "--name-only"], runner=runner, check=True
        ).stdout.splitlines()
        if any(p.startswith("scripts/ci/") for p in staged_files):
            py_proc = runner(
                [
                    "python3",
                    "-m",
                    "unittest",
                    "discover",
                    "-s",
                    "scripts/ci",
                    "-p",
                    "test_*.py",
                ],
                capture=True,
                check=False,
            )
            if py_proc.returncode != 0:
                return "Python CI unit tests failed"
        if any(ANDROID_CHANGED_RE.match(p) for p in staged_files):
            gradle_proc = runner(
                [
                    "./gradlew",
                    "--stacktrace",
                    "compileJava",
                    "compileTestJava",
                    "compileDebugJavaWithJavac",
                    *_android_unit_test_compile_tasks(),
                ],
                capture=True,
                check=False,
            )
            if gradle_proc.returncode != 0:
                return "Gradle compilation check failed"

        return None
    finally:
        os.environ.update(saved_tokens)


def cmd_handle_fix_forward(
    args: argparse.Namespace, *, runner: Runner = _default_run
) -> int:
    status = "unfixed"
    summary = "Automated fix-forward did not complete."
    root_cause = "See failed workflow run."
    changes_made = "None"
    verification = "None"
    failure_reason = "No .ci-recovery/fix_forward_result.json produced."

    data, parse_err = _load_result_json(args.result_file)
    _cleanup_recovery_workdir()
    if parse_err is not None:
        failure_reason = parse_err
    elif data is not None:
        status = str(data.get("status") or "unfixed")
        summary = str(data.get("summary") or "")
        root_cause = str(data.get("root_cause") or "")
        changes_made = str(data.get("changes_made") or "")
        verification = str(data.get("verification") or "")
        failure_reason = str(data.get("failure_reason") or "")

    orig_pr_url, _ = _orig_pr_and_failed_jobs(
        args.repo, args.failing_sha, args.run_id, runner=runner
    )
    revert_pr_url = (
        _find_open_revert_pr_url(args.repo, args.short_sha, runner=runner)
        or "Pending / not created"
    )

    has_staged_diff = False
    if status == "fixed":
        has_staged_diff = _stage_fix_forward_changes(runner=runner)
        if has_staged_diff:
            verify_err = _run_deterministic_verification(runner=runner)
            if verify_err is not None:
                status = "unfixed"
                failure_reason = (
                    f"Deterministic pre-PR verification failed ({verify_err}). "
                    f"{failure_reason}"
                ).strip()
                _run_git_no_hooks(["reset", "--hard", "HEAD"], runner=runner, check=True)
                has_staged_diff = False

    if status == "fixed" and has_staged_diff:
        _run_git_no_hooks(
            [
                "commit",
                "-m",
                f"[LLM] Fix post-merge CI failure in {args.short_sha}",
                "-m",
                f"Addresses post-merge CI failure on {args.failing_sha} ({args.run_url}). {summary}",
            ],
            runner=runner,
            check=True,
        )
        token = os.environ.get("GH_TOKEN", "")
        _push_branch_ephemeral(args.fix_branch, token=token, runner=runner)
        pr_body = (
            f"Automated fix-forward candidate for post-merge CI failure on `{args.failing_sha}` "
            f"(`{args.commit_subject}`).\n\n"
            f"- **Failed Run**: {args.run_url}\n"
            f"- **Original PR / Commit**: {orig_pr_url}\n"
            f"- **Companion Revert PR**: {revert_pr_url}\n\n"
            f"### Root Cause\n{root_cause}\n\n"
            f"### Changes Made\n{changes_made}\n\n"
            f"### Local Verification\n{verification}\n"
        )
        safe_summary = _sanitize_title_fragment(summary)
        _create_pr(
            repo=args.repo,
            head=args.fix_branch,
            title=f"[LLM] Fix post-merge CI failure in {args.short_sha}: {safe_summary}",
            body=pr_body,
            labels="ci-fix-forward,post-merge",
            runner=runner,
        )
        return 0

    if status == "fixed" and not has_staged_diff:
        failure_reason = (
            "Agent reported status 'fixed' but produced no staged repository changes. "
            f"{failure_reason}"
        ).strip()
    elif not failure_reason.strip():
        failure_reason = (
            f"Automated fix-forward stopped with status '{status}' and no failure reason."
        )

    safe_summary = _sanitize_title_fragment(summary)
    issue_body = (
        f"@{MAINTAINER_TEAM} Automated fix-forward could not safely resolve the post-merge CI "
        f"failure on `{args.failing_sha}` (`{args.commit_subject}`).\n\n"
        f"- **Failed Run**: {args.run_url}\n"
        f"- **Original PR / Commit**: {orig_pr_url}\n"
        f"- **Companion Revert PR**: {revert_pr_url}\n\n"
        f"### Root-Cause Analysis\n{root_cause}\n\n"
        f"### Attempted Changes / Verification\n{changes_made}\n\n{verification}\n\n"
        f"### Why Automated Fix Stopped\n{failure_reason}\n"
    )
    _create_issue(
        repo=args.repo,
        title=f"[CI RCA] Post-merge failure in {args.short_sha}: {safe_summary}",
        body=issue_body,
        labels="ci-failure,post-merge,automated-rca",
        runner=runner,
    )
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Post-merge CI recovery helper.")
    subparsers = parser.add_subparsers(dest="command", required=True)

    triage = subparsers.add_parser("triage")
    triage.add_argument("--repo", required=True)
    triage.add_argument("--run-id", required=True)
    triage.add_argument("--run-url", required=True)
    triage.add_argument("--run-attempt", required=True, type=int)
    triage.add_argument("--head-sha", required=True)
    triage.add_argument("--github-output", type=Path, default=None)

    pub_rev = subparsers.add_parser("publish-revert")
    pub_rev.add_argument("--repo", required=True)
    pub_rev.add_argument("--failing-sha", required=True)
    pub_rev.add_argument("--short-sha", required=True)
    pub_rev.add_argument("--commit-subject", required=True)
    pub_rev.add_argument("--run-id", required=True)
    pub_rev.add_argument("--run-url", required=True)
    pub_rev.add_argument("--revert-branch", required=True)
    pub_rev.add_argument("--agent-resolved", action="store_true")
    pub_rev.add_argument("--details", default="")

    disp = subparsers.add_parser("dispatch-intelligent-revert")
    disp.add_argument("--repo", required=True)
    disp.add_argument("--failing-sha", required=True)
    disp.add_argument("--short-sha", required=True)
    disp.add_argument("--commit-subject", required=True)
    disp.add_argument("--run-id", required=True)
    disp.add_argument("--run-url", required=True)

    intl = subparsers.add_parser("handle-intelligent-revert")
    intl.add_argument("--repo", required=True)
    intl.add_argument("--failing-sha", required=True)
    intl.add_argument("--short-sha", required=True)
    intl.add_argument("--commit-subject", required=True)
    intl.add_argument("--run-id", required=True)
    intl.add_argument("--run-url", required=True)
    intl.add_argument("--revert-branch", required=True)
    intl.add_argument(
        "--result-file", type=Path, default=Path(".ci-recovery/revert_result.json")
    )

    fix = subparsers.add_parser("handle-fix-forward")
    fix.add_argument("--repo", required=True)
    fix.add_argument("--failing-sha", required=True)
    fix.add_argument("--short-sha", required=True)
    fix.add_argument("--commit-subject", required=True)
    fix.add_argument("--run-id", required=True)
    fix.add_argument("--run-url", required=True)
    fix.add_argument("--fix-branch", required=True)
    fix.add_argument(
        "--result-file", type=Path, default=Path(".ci-recovery/fix_forward_result.json")
    )

    return parser


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    handlers = {
        "triage": cmd_triage,
        "publish-revert": cmd_publish_revert,
        "dispatch-intelligent-revert": cmd_dispatch_intelligent_revert,
        "handle-intelligent-revert": cmd_handle_intelligent_revert,
        "handle-fix-forward": cmd_handle_fix_forward,
    }
    return handlers[args.command](args)


if __name__ == "__main__":
    raise SystemExit(main())
