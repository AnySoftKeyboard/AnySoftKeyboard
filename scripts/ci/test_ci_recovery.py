#!/usr/bin/env python3
"""Unit tests for scripts/ci/ci_recovery.py."""

import argparse
import base64
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from typing import Dict, List, Optional, Sequence

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ci_recovery  # noqa: E402


class FakeRunner:
    def __init__(self, responses: Optional[Dict[str, subprocess.CompletedProcess]] = None):
        self.calls: List[List[str]] = []
        self.envs: List[Optional[Dict[str, Optional[str]]]] = []
        self.responses = responses or {}

    def __call__(
        self,
        cmd: Sequence[str],
        *,
        capture: bool = True,
        check: bool = True,
        env: Optional[Dict[str, Optional[str]]] = None,
    ) -> subprocess.CompletedProcess:
        cmd_list = list(cmd)
        self.calls.append(cmd_list)
        self.envs.append(env)
        key = " ".join(cmd_list)
        for pattern, resp in self.responses.items():
            if cmd_list[0] == "gh" and pattern.startswith("bazel "):
                continue
            if pattern in key:
                if check and resp.returncode != 0:
                    raise ci_recovery.CommandError(resp.stderr or "failed")
                return resp
        return subprocess.CompletedProcess(cmd_list, 0, stdout="", stderr="")


class CiRecoveryTest(unittest.TestCase):
    def test_triage_attempt_one_reruns_failed_jobs(self) -> None:
        runner = FakeRunner()
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="AnySoftKeyboard/AnySoftKeyboard",
                run_id="12345",
                run_url="https://github.com/run/12345",
                run_attempt=1,
                head_sha="abcdef1234567890",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("action=retried\n", text)
            self.assertIn("short_sha=abcdef1\n", text)
            self.assertTrue(
                any("actions/runs/12345/rerun-failed-jobs" in " ".join(c) for c in runner.calls)
            )

    def test_triage_loop_guard_mentions_team_and_assigns_menny(self) -> None:
        commit_payload = {
            "commit": {"message": 'Revert "Bad PR"\n\nbody', "author": {"email": "bot@example.com"}},
            "parents": [{"sha": "parent123"}],
        }
        runner = FakeRunner(
            {
                "gh api repos/o/r/commits/abcdef1234": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(commit_payload), stderr=""
                ),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="o/r",
                run_id="99",
                run_url="https://example.com/99",
                run_attempt=2,
                head_sha="abcdef1234",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            self.assertIn("action=loop_halted\n", out.read_text(encoding="utf-8"))
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("--assignee menny", joined)
            self.assertIn("@AnySoftKeyboard/maintainers", joined)

    def test_triage_skips_revert_when_parent_already_failed(self) -> None:
        commit_payload = {
            "commit": {"message": "Normal commit", "author": {"email": "dev@example.com"}},
            "parents": [{"sha": "parent999"}],
        }
        runs_payload = {"workflow_runs": [{"conclusion": "failure"}]}
        runner = FakeRunner(
            {
                "gh api repos/o/r/commits/abcdef1234/pulls": subprocess.CompletedProcess(
                    [], 0, stdout="[]", stderr=""
                ),
                "gh api repos/o/r/commits/abcdef1234": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(commit_payload), stderr=""
                ),
                "gh pr list": subprocess.CompletedProcess([], 0, stdout="0", stderr=""),
                "actions/workflows/ci-post-merge.yml/runs": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(runs_payload), stderr=""
                ),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="o/r",
                run_id="99",
                run_url="https://example.com/99",
                run_attempt=2,
                head_sha="abcdef1234",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("action=recover\n", text)
            self.assertIn("skip_revert=true\n", text)
            self.assertIn("skip_fix_forward=false\n", text)

    def test_publish_revert_assigns_menny_and_requests_team_review(self) -> None:
        runner = FakeRunner(
            {
                "commits/abcdef1234/pulls": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps([{"html_url": "https://github.com/o/r/pull/7"}]), stderr=""
                ),
                "actions/runs/99/jobs": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps({"jobs": [{"name": "tests", "conclusion": "failure", "html_url": "https://job"}]}), stderr=""
                ),
            }
        )
        old_token = os.environ.get("GH_TOKEN")
        os.environ["GH_TOKEN"] = "fake-token"
        try:
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Break build",
                run_id="99",
                run_url="https://run/99",
                revert_branch="bot-pr/ci-revert-abcdef1",
                agent_resolved=False,
                details="",
            )
            rc = ci_recovery.cmd_publish_revert(args, runner=runner)
            self.assertEqual(rc, 0)
            pr_calls = [c for c in runner.calls if c[:3] == ["gh", "pr", "create"]]
            self.assertEqual(len(pr_calls), 1)
            joined = " ".join(pr_calls[0])
            self.assertIn("--reviewer AnySoftKeyboard/maintainers", joined)
            self.assertIn("--assignee menny", joined)
            self.assertIn("--label ci-revert,post-merge", joined)
        finally:
            if old_token is None:
                os.environ.pop("GH_TOKEN", None)
            else:
                os.environ["GH_TOKEN"] = old_token

    def test_handle_fix_forward_verification_failure_files_rca_issue(self) -> None:
        runner = FakeRunner(
            {
                "diff --cached --quiet": subprocess.CompletedProcess([], 1, stdout="", stderr=""),
                "diff --cached --name-only": subprocess.CompletedProcess([], 0, stdout="README.md\n", stderr=""),
                "bazel test --config=ci_pr": subprocess.CompletedProcess([], 1, stdout="", stderr="test failed"),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            result_file = Path(tmp) / "fix.json"
            result_file.write_text(
                json.dumps(
                    {
                        "status": "fixed",
                        "summary": "Fix flake",
                        "root_cause": "Bad check",
                        "changes_made": "Updated file",
                        "verification": "ran test",
                        "failure_reason": "",
                    }
                ),
                encoding="utf-8",
            )
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Bad commit",
                run_id="99",
                run_url="https://run/99",
                fix_branch="bot-pr/ci-fix-forward-abcdef1",
                result_file=result_file,
            )
            rc = ci_recovery.cmd_handle_fix_forward(args, runner=runner)
            self.assertEqual(rc, 0)
            self.assertTrue(
                any(
                    c == ["git", "-c", "core.hooksPath=/dev/null", "reset", "--hard", "HEAD"]
                    for c in runner.calls
                )
            )
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("--assignee menny", joined)
            self.assertIn("@AnySoftKeyboard/maintainers", joined)
            self.assertIn("Deterministic pre-PR verification failed", joined)

    def test_dispatch_intelligent_revert_runs_workflow(self) -> None:
        runner = FakeRunner()
        args = argparse.Namespace(
            repo="o/r",
            failing_sha="abcdef1234",
            short_sha="abcdef1",
            commit_subject="Break main",
            run_id="99",
            run_url="https://run/99",
        )
        rc = ci_recovery.cmd_dispatch_intelligent_revert(args, runner=runner)
        self.assertEqual(rc, 0)
        wf_calls = [c for c in runner.calls if c[:4] == ["gh", "workflow", "run", "ci-intelligent-revert.yml"]]
        self.assertEqual(len(wf_calls), 1)

    def test_handle_intelligent_revert_failure_files_issue(self) -> None:
        runner = FakeRunner(
            {
                "rev-list --count": subprocess.CompletedProcess([], 0, stdout="0\n", stderr=""),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            result_file = Path(tmp) / "revert.json"
            result_file.write_text(
                json.dumps({"status": "failed", "summary": "Conflict", "details": "Could not merge"}),
                encoding="utf-8",
            )
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Break main",
                run_id="99",
                run_url="https://run/99",
                revert_branch="bot-pr/ci-revert-abcdef1",
                result_file=result_file,
            )
            rc = ci_recovery.cmd_handle_intelligent_revert(args, runner=runner)
            self.assertEqual(rc, 0)
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("--assignee menny", joined)
            self.assertIn("@AnySoftKeyboard/maintainers", joined)
            self.assertIn("--label ci-failure,revert-conflict,post-merge", joined)

    def test_handle_intelligent_revert_malformed_json_files_issue(self) -> None:
        runner = FakeRunner(
            {
                "rev-list --count": subprocess.CompletedProcess([], 0, stdout="0\n", stderr=""),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            result_file = Path(tmp) / "revert.json"
            result_file.write_text("```json\n{truncated", encoding="utf-8")
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Break main",
                run_id="99",
                run_url="https://run/99",
                revert_branch="bot-pr/ci-revert-abcdef1",
                result_file=result_file,
            )
            rc = ci_recovery.cmd_handle_intelligent_revert(args, runner=runner)
            self.assertEqual(rc, 0)
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("Failed to read/parse", joined)

    def test_handle_fix_forward_non_object_json_files_rca_issue(self) -> None:
        runner = FakeRunner()
        with tempfile.TemporaryDirectory() as tmp:
            result_file = Path(tmp) / "fix.json"
            result_file.write_text('["not", "an", "object"]', encoding="utf-8")
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Bad commit",
                run_id="99",
                run_url="https://run/99",
                fix_branch="bot-pr/ci-fix-forward-abcdef1",
                result_file=result_file,
            )
            rc = ci_recovery.cmd_handle_fix_forward(args, runner=runner)
            self.assertEqual(rc, 0)
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("expected object, got list", joined)

    def test_handle_fix_forward_fixed_without_staged_diff_sets_failure_reason(self) -> None:
        runner = FakeRunner(
            {
                "diff --cached --quiet": subprocess.CompletedProcess([], 0, stdout="", stderr=""),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            result_file = Path(tmp) / "fix.json"
            result_file.write_text(
                json.dumps(
                    {
                        "status": "fixed",
                        "summary": "No-op fix",
                        "root_cause": "Transient issue",
                        "changes_made": "None",
                        "verification": "None",
                        "failure_reason": "",
                    }
                ),
                encoding="utf-8",
            )
            args = argparse.Namespace(
                repo="o/r",
                failing_sha="abcdef1234",
                short_sha="abcdef1",
                commit_subject="Bad commit",
                run_id="99",
                run_url="https://run/99",
                fix_branch="bot-pr/ci-fix-forward-abcdef1",
                result_file=result_file,
            )
            rc = ci_recovery.cmd_handle_fix_forward(args, runner=runner)
            self.assertEqual(rc, 0)
            issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
            self.assertEqual(len(issue_calls), 1)
            joined = " ".join(issue_calls[0])
            self.assertIn("produced no staged repository changes", joined)

    def test_sanitize_title_fragment_single_line_and_bounded(self) -> None:
        raw = "\n   First line   with\tspaces " + ("x" * 150) + "\nSecond line"
        sanitized = ci_recovery._sanitize_title_fragment(raw)
        self.assertNotIn("\n", sanitized)
        self.assertLessEqual(len(sanitized), 120)
        self.assertTrue(sanitized.startswith("First line with spaces"))

    def test_deterministic_verification_scrubs_tokens_from_env(self) -> None:
        observed_envs: List[Dict[str, Optional[str]]] = []

        def capturing_runner(
            cmd: Sequence[str],
            *,
            capture: bool = True,
            check: bool = True,
            env: Optional[Dict[str, str]] = None,
        ) -> subprocess.CompletedProcess:
            observed_envs.append(
                {
                    "GH_TOKEN": os.environ.get("GH_TOKEN"),
                    "GITHUB_TOKEN": os.environ.get("GITHUB_TOKEN"),
                }
            )
            return subprocess.CompletedProcess(list(cmd), 0, stdout="", stderr="")

        old_gh = os.environ.get("GH_TOKEN")
        old_github = os.environ.get("GITHUB_TOKEN")
        os.environ["GH_TOKEN"] = "secret-gh"
        os.environ["GITHUB_TOKEN"] = "secret-github"
        try:
            err = ci_recovery._run_deterministic_verification(runner=capturing_runner)
            self.assertIsNone(err)
            self.assertTrue(observed_envs)
            for snap in observed_envs:
                self.assertIsNone(snap["GH_TOKEN"])
                self.assertIsNone(snap["GITHUB_TOKEN"])
            self.assertEqual(os.environ.get("GH_TOKEN"), "secret-gh")
            self.assertEqual(os.environ.get("GITHUB_TOKEN"), "secret-github")
        finally:
            if old_gh is None:
                os.environ.pop("GH_TOKEN", None)
            else:
                os.environ["GH_TOKEN"] = old_gh
            if old_github is None:
                os.environ.pop("GITHUB_TOKEN", None)
            else:
                os.environ["GITHUB_TOKEN"] = old_github

    def test_default_run_redacts_auth_headers_and_url_credentials(self) -> None:
        secret_b64 = base64.b64encode(b"x-access-token:super-secret-pat").decode("ascii")
        with self.assertRaises(ci_recovery.CommandError) as ctx:
            ci_recovery._default_run(
                [
                    sys.executable,
                    "-c",
                    "import sys; sys.exit(1)",
                    f"http.https://github.com/.extraheader=AUTHORIZATION: basic {secret_b64}",
                    "https://x-access-token:super-secret-pat@github.com/o/r.git",
                ],
                capture=True,
                check=True,
            )
        msg = str(ctx.exception)
        self.assertNotIn(secret_b64, msg)
        self.assertNotIn("super-secret-pat", msg)
        self.assertIn("<REDACTED>", msg)

    def test_default_run_drops_none_env_keys(self) -> None:
        old_val = os.environ.get("GH_TOKEN")
        os.environ["GH_TOKEN"] = "should-not-leak"
        try:
            proc = ci_recovery._default_run(
                [
                    sys.executable,
                    "-c",
                    "import os; print(os.environ.get('GH_TOKEN', 'ABSENT'))",
                ],
                env={"GH_TOKEN": None},
            )
            self.assertEqual(proc.stdout.strip(), "ABSENT")
        finally:
            if old_val is None:
                os.environ.pop("GH_TOKEN", None)
            else:
                os.environ["GH_TOKEN"] = old_val

    def test_push_branch_ephemeral_uses_askpass_disables_hooks_and_cleans_up(self) -> None:
        token = "ghp_super_secret_token_value"
        b64_token = base64.b64encode(f"x-access-token:{token}".encode("utf-8")).decode("ascii")
        observed_askpass: List[Path] = []
        observed_cmd: List[str] = []
        observed_env: Dict[str, Optional[str]] = {}
        askpass_outputs: List[str] = []

        def fake_push(
            cmd: Sequence[str],
            *,
            capture: bool = True,
            check: bool = True,
            env: Optional[Dict[str, Optional[str]]] = None,
        ) -> subprocess.CompletedProcess:
            observed_cmd.extend(cmd)
            assert env is not None
            observed_env.update(env)
            askpass_path = Path(str(env["GIT_ASKPASS"]))
            observed_askpass.append(askpass_path)
            self.assertTrue(askpass_path.is_file())
            self.assertNotIn(token, askpass_path.read_text(encoding="utf-8"))
            sub_env = os.environ.copy()
            sub_env["CI_GIT_PUSH_USER"] = str(env["CI_GIT_PUSH_USER"])
            sub_env["CI_GIT_PUSH_TOKEN"] = str(env["CI_GIT_PUSH_TOKEN"])
            user_out = subprocess.run(
                [str(askpass_path), "Username for 'https://github.com': "],
                text=True,
                capture_output=True,
                env=sub_env,
                check=True,
            ).stdout.strip()
            pass_out = subprocess.run(
                [str(askpass_path), "Password for 'https://x-access-token@github.com': "],
                text=True,
                capture_output=True,
                env=sub_env,
                check=True,
            ).stdout.strip()
            askpass_outputs.extend([user_out, pass_out])
            return subprocess.CompletedProcess(list(cmd), 0, stdout="", stderr="")

        old_user = os.environ.pop("GH_USER", None)
        try:
            ci_recovery._push_branch_ephemeral("bot-pr/ci-revert-abc1234", token=token, runner=fake_push)
        finally:
            if old_user is not None:
                os.environ["GH_USER"] = old_user
        joined_cmd = " ".join(observed_cmd)
        self.assertNotIn(token, joined_cmd)
        self.assertNotIn(b64_token, joined_cmd)
        self.assertNotIn("extraheader", joined_cmd)
        self.assertIn("-c core.hooksPath=/dev/null", joined_cmd)
        self.assertIn("-c credential.helper=", joined_cmd)
        self.assertEqual(observed_env.get("GIT_TERMINAL_PROMPT"), "0")
        self.assertIsNone(observed_env.get("GH_TOKEN"))
        self.assertIsNone(observed_env.get("GITHUB_TOKEN"))
        self.assertIsNone(observed_env.get("GH_USER"))
        self.assertEqual(askpass_outputs, ["x-access-token", token])
        self.assertEqual(len(observed_askpass), 1)
        self.assertFalse(observed_askpass[0].exists())

    def test_push_branch_ephemeral_uses_configured_username(self) -> None:
        observed_users: List[str] = []

        def fake_push(
            cmd: Sequence[str],
            *,
            capture: bool = True,
            check: bool = True,
            env: Optional[Dict[str, Optional[str]]] = None,
        ) -> subprocess.CompletedProcess:
            assert env is not None
            askpass_path = Path(str(env["GIT_ASKPASS"]))
            sub_env = os.environ.copy()
            sub_env["CI_GIT_PUSH_USER"] = str(env["CI_GIT_PUSH_USER"])
            sub_env["CI_GIT_PUSH_TOKEN"] = str(env["CI_GIT_PUSH_TOKEN"])
            user_out = subprocess.run(
                [str(askpass_path), "Username for 'https://github.com': "],
                text=True,
                capture_output=True,
                env=sub_env,
                check=True,
            ).stdout.strip()
            observed_users.append(user_out)
            return subprocess.CompletedProcess(list(cmd), 0, stdout="", stderr="")

        old_user = os.environ.get("GH_USER")
        os.environ["GH_USER"] = "anysoftkeyboard-bot"
        try:
            ci_recovery._push_branch_ephemeral(
                "bot-pr/ci-revert-abc1234",
                token="ghp_test_token",
                runner=fake_push,
            )
            self.assertEqual(observed_users, ["anysoftkeyboard-bot"])
        finally:
            if old_user is None:
                os.environ.pop("GH_USER", None)
            else:
                os.environ["GH_USER"] = old_user

    def test_handle_fix_forward_success_disables_hooks_and_scrubs_tokens(self) -> None:
        runner = FakeRunner(
            {
                "diff --cached --quiet": subprocess.CompletedProcess([], 1, stdout="", stderr=""),
                "diff --cached --name-only": subprocess.CompletedProcess([], 0, stdout="README.md\n", stderr=""),
            }
        )
        old_token = os.environ.get("GH_TOKEN")
        os.environ["GH_TOKEN"] = "fake-fix-token"
        try:
            with tempfile.TemporaryDirectory() as tmp:
                result_file = Path(tmp) / "fix.json"
                result_file.write_text(
                    json.dumps(
                        {
                            "status": "fixed",
                            "summary": "Fix build",
                            "root_cause": "Typo",
                            "changes_made": "Fixed typo",
                            "verification": "Passed",
                            "failure_reason": "",
                        }
                    ),
                    encoding="utf-8",
                )
                args = argparse.Namespace(
                    repo="o/r",
                    failing_sha="abcdef1234",
                    short_sha="abcdef1",
                    commit_subject="Bad commit",
                    run_id="99",
                    run_url="https://run/99",
                    fix_branch="bot-pr/ci-fix-forward-abcdef1",
                    result_file=result_file,
                )
                rc = ci_recovery.cmd_handle_fix_forward(args, runner=runner)
                self.assertEqual(rc, 0)
                git_calls = [
                    (cmd, env)
                    for cmd, env in zip(runner.calls, runner.envs)
                    if cmd and cmd[0] == "git"
                ]
                self.assertTrue(git_calls)
                for cmd, env in git_calls:
                    self.assertEqual(cmd[:3], ["git", "-c", "core.hooksPath=/dev/null"])
                    assert env is not None
                    self.assertIsNone(env.get("GH_TOKEN"))
                    self.assertIsNone(env.get("GITHUB_TOKEN"))
                self.assertTrue(any("commit" in cmd for cmd, _ in git_calls))
                self.assertTrue(any("push" in cmd for cmd, _ in git_calls))
        finally:
            if old_token is None:
                os.environ.pop("GH_TOKEN", None)
            else:
                os.environ["GH_TOKEN"] = old_token

    def test_triage_handles_empty_commit_message(self) -> None:
        commit_payload = {
            "commit": {"message": "", "author": {"email": "dev@example.com"}},
            "parents": [],
        }
        runner = FakeRunner(
            {
                "gh api repos/o/r/commits/abcdef1234/pulls": subprocess.CompletedProcess(
                    [], 0, stdout="[]", stderr=""
                ),
                "gh api repos/o/r/commits/abcdef1234": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(commit_payload), stderr=""
                ),
                "gh pr list": subprocess.CompletedProcess([], 0, stdout="0", stderr=""),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="o/r",
                run_id="99",
                run_url="https://example.com/99",
                run_attempt=2,
                head_sha="abcdef1234",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("action=recover\n", text)
            self.assertIn("commit_subject=\n", text)

    def test_android_unit_test_compile_tasks_skips_modules_without_tests(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "ime" / "app" / "src" / "test").mkdir(parents=True)
            (root / "ime" / "app" / "build.gradle").write_text("", encoding="utf-8")
            (root / "ime" / "touchoffset" / "src" / "test").mkdir(parents=True)
            (root / "ime" / "touchoffset" / "build.gradle").write_text(
                "apply plugin: 'java-library'\n", encoding="utf-8"
            )
            (root / "ime" / "addons" / "keyboard_themes" / "src" / "main").mkdir(parents=True)
            (root / "ime" / "addons" / "keyboard_themes" / "build.gradle").write_text(
                "", encoding="utf-8"
            )
            (root / "addons" / "base" / "apk" / "src" / "test").mkdir(parents=True)
            (root / "addons" / "base" / "apk" / "build.gradle").write_text("", encoding="utf-8")
            tasks = ci_recovery._android_unit_test_compile_tasks(root)
            self.assertEqual(
                tasks,
                [
                    ":ime:app:compileDebugUnitTestJavaWithJavac",
                    ":ime:touchoffset:compileTestJava",
                    ":addons:base:apk:compileDebugUnitTestJavaWithJavac",
                ],
            )

    def test_deterministic_verification_runs_python_tests_when_ci_scripts_staged(self) -> None:
        runner = FakeRunner(
            {
                "diff --cached --name-only": subprocess.CompletedProcess(
                    [], 0, stdout="scripts/ci/ci_recovery.py\n", stderr=""
                ),
            }
        )
        err = ci_recovery._run_deterministic_verification(runner=runner)
        self.assertIsNone(err)
        self.assertTrue(
            any(
                c[:4] == ["python3", "-m", "unittest", "discover"]
                and "scripts/ci" in c
                for c in runner.calls
            )
        )

    def test_handle_fix_forward_cleans_up_ci_recovery_dir(self) -> None:
        runner = FakeRunner(
            {
                "diff --cached --quiet": subprocess.CompletedProcess([], 0, stdout="", stderr=""),
            }
        )
        old_cwd = os.getcwd()
        with tempfile.TemporaryDirectory() as tmp:
            os.chdir(tmp)
            try:
                recovery_dir = Path(".ci-recovery")
                (recovery_dir / "ci_failure_context").mkdir(parents=True)
                (recovery_dir / "ci_failure_context" / "commit_meta.txt").write_text(
                    "meta", encoding="utf-8"
                )
                result_file = recovery_dir / "fix_forward_result.json"
                result_file.write_text(
                    json.dumps(
                        {
                            "status": "unfixed",
                            "summary": "Cannot fix automatically",
                            "root_cause": "Complex failure",
                            "changes_made": "None",
                            "verification": "None",
                            "failure_reason": "Needs manual intervention",
                        }
                    ),
                    encoding="utf-8",
                )
                args = argparse.Namespace(
                    repo="o/r",
                    failing_sha="abcdef1234",
                    short_sha="abcdef1",
                    commit_subject="Bad commit",
                    run_id="99",
                    run_url="https://run/99",
                    fix_branch="bot-pr/ci-fix-forward-abcdef1",
                    result_file=result_file,
                )
                rc = ci_recovery.cmd_handle_fix_forward(args, runner=runner)
                self.assertEqual(rc, 0)
                self.assertFalse(recovery_dir.exists())
                issue_calls = [c for c in runner.calls if c[:3] == ["gh", "issue", "create"]]
                self.assertEqual(len(issue_calls), 1)
                self.assertIn("Needs manual intervention", " ".join(issue_calls[0]))
            finally:
                os.chdir(old_cwd)

    def test_triage_skips_revert_when_only_deploy_request_failed(self) -> None:
        commit_payload = {
            "commit": {"message": "Normal commit", "author": {"email": "dev@example.com"}},
            "parents": [],
        }
        jobs_payload = {
            "jobs": [
                {"name": "post-merge-all-green", "conclusion": "success"},
                {"name": "deploy-request", "conclusion": "failure"},
            ]
        }
        runner = FakeRunner(
            {
                "gh api repos/o/r/commits/abcdef1234/pulls": subprocess.CompletedProcess(
                    [], 0, stdout="[]", stderr=""
                ),
                "gh api repos/o/r/commits/abcdef1234": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(commit_payload), stderr=""
                ),
                "gh pr list": subprocess.CompletedProcess([], 0, stdout="0", stderr=""),
                "actions/runs/99/jobs": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(jobs_payload), stderr=""
                ),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="o/r",
                run_id="99",
                run_url="https://example.com/99",
                run_attempt=2,
                head_sha="abcdef1234",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("action=recover\n", text)
            self.assertIn("skip_revert=true\n", text)
            self.assertIn("skip_fix_forward=false\n", text)

    def test_triage_keeps_revert_when_verification_job_failed(self) -> None:
        commit_payload = {
            "commit": {"message": "Normal commit", "author": {"email": "dev@example.com"}},
            "parents": [],
        }
        jobs_payload = {
            "jobs": [
                {"name": "full-verification / tests (app)", "conclusion": "failure"},
                {"name": "post-merge-all-green", "conclusion": "failure"},
                {"name": "deploy-request", "conclusion": "skipped"},
            ]
        }
        runner = FakeRunner(
            {
                "gh api repos/o/r/commits/abcdef1234/pulls": subprocess.CompletedProcess(
                    [], 0, stdout="[]", stderr=""
                ),
                "gh api repos/o/r/commits/abcdef1234": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(commit_payload), stderr=""
                ),
                "gh pr list": subprocess.CompletedProcess([], 0, stdout="0", stderr=""),
                "actions/runs/99/jobs": subprocess.CompletedProcess(
                    [], 0, stdout=json.dumps(jobs_payload), stderr=""
                ),
            }
        )
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "out.txt"
            args = argparse.Namespace(
                repo="o/r",
                run_id="99",
                run_url="https://example.com/99",
                run_attempt=2,
                head_sha="abcdef1234",
                github_output=out,
            )
            rc = ci_recovery.cmd_triage(args, runner=runner)
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("action=recover\n", text)
            self.assertIn("skip_revert=false\n", text)


if __name__ == "__main__":
    unittest.main()
