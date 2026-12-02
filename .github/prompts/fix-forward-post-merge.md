# Fix-Forward Post-Merge CI Failure Task

A post-merge CI check (`ci-post-merge`) failed on `main`. You are on branch `bot-pr/ci-fix-forward-<short-sha>` based on `origin/main`.

## Your Instructions

1. Read `AGENTS.md` first and follow every repository constraint (do not add 3rd-party dependencies, use inclusive naming, put any extra temporary files in `scratch/`).
2. Read the collected failure context under `.ci-recovery/ci_failure_context/`:
   - `failed_jobs.json`
   - `failed_logs.txt`
   - `commit_meta.txt`
   - `commit_diff.patch`
   - `artifacts/` (any downloaded test, lint, or checkstyle reports)
3. Identify the exact root cause of the post-merge CI failure.
4. Decide whether a **minimal, safe, targeted fix** can resolve the failure without sacrificing test coverage or altering intended behavior:
   - If YES:
     a. Implement the minimal fix.
     b. Run `bazel run //:format` (run commands individually without shell chaining like `&&` or redirections).
     c. Locally run the specific failing Gradle or Bazel command(s) to verify the fix passes (for Bazel tests, always pass `--test_output=errors` so failures print to stdout; never read or shell into paths outside the workspace root such as `/home/runner/.bazel/...` or `/home/runner/.gemini/...`; for checkstyle/tasks, run `./gradlew --stacktrace tasks checkstyleMain --continue` directly rather than any script that resets git state).
     d. Do **not** commit or push — the workflow handles committing and opening the PR if verified changes exist. Ensure any temporary files remain inside `scratch/` and leave no stray untracked artifacts in the repo root (`.ci-recovery/` is managed and cleaned up by the workflow).
     e. Write `.ci-recovery/fix_forward_result.json` with `"status": "fixed"`.
   - If NO (the failure is architectural, ambiguous, requires new dependencies/secrets, or verification still fails):
     a. Revert any experimental edits (`git checkout -- .`).
     b. Write `.ci-recovery/fix_forward_result.json` with `"status": "unfixed"` and a thorough `root_cause` and `failure_reason`.

## Required Output Schema (`.ci-recovery/fix_forward_result.json`)

```json
{
  "status": "fixed",
  "summary": "Short one-line summary of the fix or failure",
  "root_cause": "Detailed markdown root-cause analysis",
  "changes_made": "What was changed and why (or what was attempted)",
  "verification": "Exact commands run and their observed outcomes",
  "failure_reason": ""
}
```
