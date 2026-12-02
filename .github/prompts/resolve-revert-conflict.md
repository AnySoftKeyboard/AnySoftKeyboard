# Resolve Revert Conflict Task

A post-merge CI check failed on `main`, and an automated `git revert` of the failing commit hit merge conflicts because subsequent commits landed on `main`.

## Your Instructions

1. Read `AGENTS.md` first and follow all repository rules.
2. Inspect the current conflicted git state (`git status`, `git diff`, and `git show REVERT_HEAD` / `git log -n 10 --oneline`).
3. Resolve every conflict marker cleanly so that the offending commit (`REVERT_HEAD`) is fully reverted while **preserving** all subsequent commits on `main`.
   - Do not leave any `<<<<<<<`, `=======`, or `>>>>>>>` markers in any file.
   - Stage resolved files with `git add` and complete the revert with `git revert --continue --no-edit`.
4. Run formatting and a fast verification check (run commands individually without shell chaining like `&&` or redirections):
   - `bazel run //:format` (if any tracked files changed after formatting, amend the revert commit with `git commit --amend --no-edit`).
   - Run a fast compile/test check relevant to the touched files (e.g., `bazel test --config=ci_pr --test_output=errors //...` and/or `./gradlew compileDebugJavaWithJavac compileDebugUnitTestJavaWithJavac` if Android/Gradle files were touched; never read or shell into paths outside the workspace root such as `/home/runner/.bazel/...`).
5. Write a JSON result file at `.ci-recovery/revert_result.json` with this exact schema:
   ```json
   {
     "status": "resolved",
     "summary": "Short one-line summary of the conflict resolution",
     "details": "Detailed markdown explanation of conflicts resolved and verification run"
   }
   ```
   If you cannot safely resolve the conflicts or verification fails, abort cleanly (do not push broken state) and set `"status": "failed"` in `.ci-recovery/revert_result.json` with details explaining why.
