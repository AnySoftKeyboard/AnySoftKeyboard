# Agent Implementation Prompt: New AnySoftKeyboard CI/CD Pipeline

> **How to use this document**: Provide this file as the primary prompt to a coding agent working in a clean branch based on latest `origin/main`. The agent must read `docs/CICD.md` and `AGENTS.md` first and execute the phases in order.

---

## Prompt

You are implementing a new four-stage CI/CD pipeline with automated post-merge failure recovery for **AnySoftKeyboard**, strictly following the architecture in `docs/CICD.md` and all repository rules in `AGENTS.md`.

### 0. Pre-Flight Requirements

1. Read `AGENTS.md` and `docs/CICD.md` in full before making any edits.
2. Inspect the existing CI/CD files to ensure exact compatibility with current versions, secrets, and tooling:
   - `.github/workflows/checks.yml`
   - `.github/workflows/deploy.yml`
   - `.github/workflows/code_review.yml`
   - `.github/actionlint.yaml`
   - `.github/actions/deploy-request/action.yml`
   - `.github/actions/setup-hermetiq/action.yml`
   - `.github/actions/setup-robolectric/action.yml`
   - `scripts/modules_sharder.py`
   - `scripts/ci/ci_setup.sh`, `scripts/ci/ci_check.sh`, `scripts/ci/ci_check_lint.sh`, `scripts/ci/ci_fix_fs.sh`, `scripts/ci/ci_merge_to_default_branch.sh`
   - `js/check_all_green/index.ts`, `js/check_all_green/green_checker.ts` (and its `.test.ts` file)
   - `codecov.yml`
   - `.bazelrc` and `js/ts_test.bzl`
3. **Hard Constraints**:
   - Do **not** add new 3rd-party npm/Gradle/Bazel dependencies without explicit user approval.
   - Do **not** modify `.github/workflows/deploy.yml`, `.github/workflows/deployment_promote.yml`, `.github/workflows/manual_deploy.yml`, or `.github/actions/deploy/*` — CD stays as today.
   - Use inclusive naming everywhere (no `dummy`, `blacklist`, `whitelist`, `master` except existing secret names like `BOT_MASTER_RW_GITHUB_TOKEN`).
   - Pin all GitHub Actions to the exact versions already used in `.github/workflows/checks.yml` (and pin `google-github-actions/run-gemini-cli` to a specific released version tag).
   - Before every commit, run `bazel run //:format`, `bazel test //...`, and `actionlint` (`bazel run @multitool//tools/actionlint:cwd -- -config-file "$PWD/.github/actionlint.yaml"`).
   - Never add AI attribution to commit messages; prefix commit titles with `[LLM]`.

---

### Phase 1: Shared Composite Action & Core Tooling Updates

1. **Create `.github/actions/setup-android-gradle/action.yml`**:
   - Extract the repeated Android/Gradle setup steps from `checks.yml`:
     - `actions/setup-java@v5.2.0` (Temurin, Java 21)
     - `android-actions/setup-android@v4` (`cmdline-tools-version: 13114758`)
     - Install NDK `29.0.14206865` via `sdkmanager`
     - `gradle/actions/setup-gradle@v5`
     - Run `./scripts/ci/ci_setup.sh`
   - Add an optional boolean input `install-imagemagick` (default `'false'`) for `deploy-dry-run` shards.
   - Ensure `shell: bash` is set on all `run` steps in the composite action.

2. **Update `js/check_all_green/` to support skipped jobs**:
   - Inspect `js/check_all_green/green_checker.ts` and its unit tests.
   - Ensure that jobs with `result === 'skipped'` are treated as non-failing (i.e., `success` and `skipped` both pass; `failure` and `cancelled` fail), so affected-scope PR jobs that are legitimately skipped do not fail `pr-all-green`.
   - Add/update unit tests in `js/check_all_green/*.test.ts` covering:
     - All `success` -> pass
     - Mix of `success` and `skipped` -> pass
     - Any `failure` with `skipped` -> fail
     - Any `cancelled` -> fail
   - Verify with `bazel test //js/check_all_green/...`.

3. **Add Bazel Phase Tag Filtering (`.bazelrc` & `js/ts_test.bzl`)**:
   - Update `js/ts_test.bzl` so `ts_test(...)` accepts an optional `tags = []` parameter and forwards `tags = tags` to `js_test(...)`.
   - Add named phase configs to `.bazelrc`:
     ```text
     # CI phase test filtering
     test:ci_pr --test_tag_filters=-ci:postmerge,-manual
     test:ci_merge_queue --test_tag_filters=ci:merge_queue,-manual
     coverage:ci_post_merge --test_tag_filters=-manual
     ```
   - Tag at least one fast repo-wide contract test (e.g., `//js/check_all_green:green_checker_tests` in `js/check_all_green/BUILD.bazel`) with `tags = ["ci:merge_queue"]` so `bazel test --config=ci_merge_queue //...` always matches at least one target (avoiding Bazel exit code `4` for zero tests found).
   - Verify all three configs locally:
     - `bazel test --config=ci_pr //...`
     - `bazel test --config=ci_merge_queue //...`
     - `bazel coverage --config=ci_post_merge --build_tests_only //...`

4. **Create root `codecov.yml` with Carryforward Flags**:
   - Configure `coverage.status.project` (`target: auto`, `threshold: 5%`, `base: auto`, `if_not_found: error`) and `coverage.status.patch` (`target: auto`, `if_not_found: success`) plus `flag_coverage_not_uploaded_behavior: pass`.
   - Enable `carryforward: true` globally (`flag_management.default_rules.carryforward: true`) and explicitly for the five flags:
     - `tooling-unit-test` (Bazel)
     - `android-ime` (`app`, `non_app`)
     - `android-addons` (`addons_0`, `addons_1`, `addons_2`)
     - `android-all-sdks` (`app_all_sdks`)
     - `android-all-addons` (`app_all_addons`)

---

### Phase 2: Stage 1 — Pre-Merge PR Workflow (`.github/workflows/ci-pr.yml`)

Create `.github/workflows/ci-pr.yml`:

- **Name**: `ci-pr`
- **Triggers**:
  - `pull_request` (branches: `['*']`, types: `[opened, synchronize, reopened]`)
- **Concurrency**:
  - `group: ci-pr-${{ github.event.pull_request.number }}`
  - `cancel-in-progress: true`
- **Permissions**: `contents: read`.
- **Jobs**:
  1. `detect-scope`:
     - Runs only when `!startsWith(github.base_ref, 'release-branch-') && !contains(github.event.pull_request.labels.*.name, 'ci:full')`.
     - Zero git checkout; calls `gh api --paginate "repos/${REPO}/pulls/${PR_NUM}/files"` (falling back to both buckets `true` if API fails or hits 3,000 files).
     - Computes `run_ime`, `run_addons`, `has_android_changes`, and `test_shards` JSON array (`non_app`/`app` when `run_ime == true`, `addons_0/1/2` when `run_addons == true`).
  2. `bazel`:
     - Runs on normal PRs: `bazel query //...`, `bazel build //...`, `bazel coverage --config=ci_pr --build_tests_only //...` (fast, excludes `ci:postmerge`), `//js/checkers`, `actionlint`, `//tools:format.check`, and uploads Codecov flag `tooling-unit-test` with `codecov.yml`.
  3. `static-checks`:
     - `needs: [detect-scope]`
     - `if: needs.detect-scope.outputs.has_android_changes == 'true'`
     - Uses `./.github/actions/setup-android-gradle`, runs `./scripts/ci/ci_check.sh`, `ci_fix_fs.sh`, uploads checkstyle reports.
  4. `lint-debug`:
     - `needs: [detect-scope]`
     - `if: needs.detect-scope.outputs.has_android_changes == 'true'`
     - Uses `./.github/actions/setup-android-gradle`, runs `./gradlew --stacktrace :ime:app:lintDebug --continue`, uploads lint reports.
  5. `robolectric-jars`:
     - `needs: [detect-scope]`
     - `if: needs.detect-scope.outputs.has_android_changes == 'true'`
     - Uses `./.github/actions/setup-robolectric` with `download-on-miss: 'true'`.
  6. `tests`:
     - `needs: [detect-scope, robolectric-jars]`
     - `if: needs.detect-scope.outputs.has_android_changes == 'true'`
     - Dynamic matrix: `shard_variant: ${{ fromJSON(needs.detect-scope.outputs.test_shards) }}`
     - Uses `./.github/actions/setup-android-gradle` and `./.github/actions/setup-robolectric`.
     - Runs `scripts/modules_sharder.py` with Jacoco coverage tasks (`testDebugUnitTest,testDebugUnitTestCoverage` for `non_app`/`addons_*`, and `testDebugUnitTest` + `ime:app:testDebugUnitTestCoverage` for `app`, where `modules_sharder.py` appends `-PexcludeTestClasses="**/*AllSdkTest*"`).
     - Uploads Jacoco coverage to Codecov (`codecov.yml`) using `android-ime` (`app`/`non_app`) or `android-addons` (`addons_0/1/2`).
     - Uploads test failure reports.
  7. `full-verification`:
     - `if: ${{ startsWith(github.base_ref, 'release-branch-') || contains(github.event.pull_request.labels.*.name, 'ci:full') }}`
     - Invokes reusable `.github/workflows/_full-verification.yml` so release-branch and `ci:full` PRs run the complete verification suite without duplicating workflow YAML.
  8. `pr-all-green`:
     - `needs: [detect-scope, bazel, static-checks, lint-debug, robolectric-jars, tests, ...]`
     - `if: always()`
     - Runs `bazel run //js/check_all_green -- --github_event_file ...`.

---

### Phase 3: Stage 2 — Merge Queue Workflow (`.github/workflows/ci-merge-queue.yml`)

Create `.github/workflows/ci-merge-queue.yml`:

- **Name**: `ci-merge-queue`
- **Triggers**:
  ```yaml
  on:
    merge_group:
      types: [checks_requested]
  ```
- **Permissions**: `contents: read`, `pull-requests: write`.
- **Jobs**:
  1. `bazel-build`:
     - Runs `bazel build //...`, `bazel test --config=ci_merge_queue //...`, `bazel run //js/checkers -- --root_dir "${{ github.workspace }}"`, `bazel run //tools:format.check`, and `actionlint`.
  2. `android-compile`:
     - Timeout: 20 minutes.
     - Uses `./.github/actions/setup-android-gradle`.
     - Runs pure-Java and Android debug compile/assembly verification:
       ```bash
       ./gradlew --stacktrace \
         compileJava \
         compileTestJava \
         compileDebugJavaWithJavac \
         compileDebugUnitTestJavaWithJavac \
         :ime:app:assembleDebug \
         :api:assembleDebug \
         :addons:base:assembleDebug
       ```
     - Runs `./scripts/ci/ci_fix_fs.sh` (`if: always()`).
  3. `merge-queue-all-green`:
     - `needs: [bazel-build, android-compile]`
     - `if: always()`
     - Runs `//js/check_all_green`.
     - **Failure notification step (`if: failure()`)**:
       - Extracts PR number(s) from `${{ github.ref_name }}` (pattern `pr-([0-9]+)-`) and resolves associated PRs via `commits/{sha}/pulls` for commits bounded by `merge_group.base_sha..HEAD`.
       - For each PR number, uses `gh pr comment` to notify the author that the PR was evicted from the Merge Queue, remains **open**, and links directly to `${{ github.server_url }}/${{ github.repository }}/actions/runs/${{ github.run_id }}`.
       - Does not fail the step if commenting fails (`continue-on-error: true`), while preserving the `merge-queue-all-green` job failure exit code.

---

### Phase 4: Stage 3 & 4 — Post-Merge Verification & CD Trigger (`.github/workflows/ci-post-merge.yml`)

Create `.github/workflows/ci-post-merge.yml` (and optionally `.github/workflows/_full-verification.yml` if shared with release-branch PRs):

- **Name**: `ci-post-merge`
- **Triggers**:
  ```yaml
  on:
    push:
      paths-ignore:
        - deployment/halt_deployment_marker
      branches:
        - main
        - 'release-branch-*-v*.*-r*'
    workflow_dispatch:
  ```
- **No `cancel-in-progress`**.
- **Jobs**:
  - `full-verification` (`uses: ./.github/workflows/_full-verification.yml`, `secrets: inherit`) runs the 6 verification jobs using `./.github/actions/setup-android-gradle`:
    - `bazel` (with `bazel coverage --config=ci_post_merge --build_tests_only //...`, binary smoke tests, Codecov `tooling-unit-test`)
    - `static-checks`
    - `linters` (all 4 variants + OOM log check + reports)
    - `robolectric-jars`
    - `tests` (all 7 shards + Jacoco coverage + split Codecov flags `android-addons`, `android-ime`, `android-all-sdks`, `android-all-addons` + reports)
    - `deploy-dry-run` (all 4 shards with `install-imagemagick: 'true'`)
    - `full-verification-all-green` (reusable gate via `//js/check_all_green`)
  - `post-merge-all-green` (`needs: [full-verification]`, `if: always()`, `//js/check_all_green`)
  - **CD Handoff (`deploy-request`)**:
    - `if: github.event_name == 'push'`
    - `needs: [post-merge-all-green]`
    - Exact same `.github/actions/deploy-request` invocation as legacy `checks.yml` (`deploy_mode: force_new`).
  - **Release Branch Merge-Back (`merge-to-main`)**:
    - `if: github.event_name == 'push' && startsWith(github.ref, 'refs/heads/release-branch-')`
    - `needs: [post-merge-all-green]`
    - Exact same `scripts/ci/ci_merge_to_default_branch.sh` + `peter-evans/create-pull-request@v8.1.1` job as legacy `checks.yml`.

---

### Phase 5: Post-Merge Failure Recovery (`.github/workflows/ci-post-merge-recovery.yml`)

Create the helper scripts, Gemini CLI prompt templates, and recovery workflow:

1. **Create `scripts/ci/ci_auto_revert.sh`**:
   - Args: `<failing_sha> <revert_branch>`
   - Validates git state, creates `<revert_branch>` from `origin/main`.
   - Checks if `<failing_sha>` is a merge commit (`git rev-list --parents -n 1 "$FAILING_SHA" | awk '{print NF}'` > 2).
   - Runs `git revert -m 1 --no-edit "$FAILING_SHA"` (for merge commits) or `git revert --no-edit "$FAILING_SHA"` (for regular commits).
   - Exits `0` if revert succeeded cleanly; exits `2` (leaving conflict markers in working tree) if `git revert` failed due to conflicts; exits `1` on unexpected errors.

2. **Create `scripts/ci/ci_collect_failure_context.sh`**:
   - Args: `<run_id> <failing_sha> <output_dir>`
   - Uses `gh api` / `gh run view` (with `GH_TOKEN`) to:
     - Write `failed_jobs.json` (names, conclusions, URLs of failed jobs in `<run_id>`).
     - Write `failed_logs.txt` (`gh run view "$RUN_ID" --log-failed`, keeping the last 1,500 lines / ~60 KB so it fits comfortably in LLM context).
     - Download test/lint/checkstyle artifacts from `<run_id>` into `<output_dir>/artifacts/` (best-effort, ignore missing).
     - Write `commit_diff.patch` (`git show "$FAILING_SHA"` truncated to 40 KB if huge) and `commit_meta.txt`.

3. **Create Gemini CLI Prompt Templates**:
   - `.github/prompts/resolve-revert-conflict.md`:
     - Instructs Gemini CLI to inspect conflicted files (`git status`, `git diff`), resolve conflict markers so `<failing_sha>` is cleanly reverted while preserving subsequent commits on `main`, run `git add` + `git revert --continue --no-edit`, run `bazel run //:format` and a fast compile check, and write `scratch/revert_result.json` (`{"status": "resolved" | "failed", "summary": "...", "details": "..."}`).
   - `.github/prompts/fix-forward-post-merge.md`:
     - Instructs Gemini CLI to read `AGENTS.md` and `scratch/ci_failure_context/*`, identify root cause, implement a minimal fix without adding 3rd-party dependencies, run the specific failing Gradle/Bazel check(s) locally + `bazel run //:format`, and write `scratch/fix_forward_result.json` (`{"status": "fixed" | "unfixed", "summary": "...", "root_cause": "...", "changes_made": "...", "verification": "...", "failure_reason": "..."}`).

4. **Create `.github/workflows/ci-post-merge-recovery.yml`**:
   - **Name**: `ci-post-merge-recovery`
   - **Trigger**:
     ```yaml
     on:
       workflow_run:
         workflows: ['ci-post-merge']
         types: [completed]
     ```
   - **Permissions**: `contents: write`, `pull-requests: write`, `issues: write`, `actions: write`.
   - **Jobs**:
     1. **`retry-or-triage`**:
        - Runs only when `github.event.workflow_run.conclusion == 'failure' && github.event.workflow_run.head_branch == 'main' && github.event.workflow_run.event == 'push'`.
        - If `github.event.workflow_run.run_attempt == 1`:
          - Calls `gh api -X POST "repos/${{ github.repository }}/actions/runs/${{ github.event.workflow_run.id }}/rerun-failed-jobs"` using `BOT_MASTER_RW_GITHUB_TOKEN`.
          - Sets output `action=retried` and exits.
        - If `run_attempt >= 2`:
          - Checks out `main` (`fetch-depth: 10`), inspects commit message and author of `head_sha`.
          - If commit is already a revert/recovery commit (`^Revert "` or branch/PR from recovery bot): opens a high-priority GitHub Issue (`ci-failure`, `post-merge`, `needs-human`) and sets `action=loop_halted`.
          - Checks whether the parent commit (`head_sha^1`) already failed `ci-post-merge` on `main`; if so, sets `skip_revert=true` to avoid blaming a subsequent commit.
          - Checks if `bot-pr/ci-revert-<short-sha>` or `bot-pr/ci-fix-forward-<short-sha>` already has an open PR, sets outputs `action=recover`, `short_sha`, `failing_sha`, `run_id`, `run_url`, `skip_revert`, `skip_fix_forward`.
     2. **`auto-revert`**:
        - `needs: [retry-or-triage]`
        - `if: needs.retry-or-triage.outputs.action == 'recover' && needs.retry-or-triage.outputs.skip_revert != 'true'`
        - Checks out with `persist-credentials: false`; `BOT_MASTER_RW_GITHUB_TOKEN` is only passed to the final `git push` / `gh` steps.
        - Runs `scripts/ci/ci_auto_revert.sh`.
        - On exit `0`: pushes `bot-pr/ci-revert-<short-sha>` and opens Revert PR via `gh pr create` (for human review, requesting `AnySoftKeyboard/maintainers`, labels `ci-revert`, `post-merge`).
        - On exit `2` (conflict): invokes `google-github-actions/run-gemini-cli` with `GEMINI_API_KEY: ${{ secrets.GEMINI_API_KEY }}` and `.github/prompts/resolve-revert-conflict.md`.
          - Reads `scratch/revert_result.json`: if `resolved`, pushes and opens Revert PR with label `agent-resolved-revert`; if `failed`, opens GitHub Issue (`ci-failure`, `revert-conflict`).
     3. **`fix-forward`**:
        - `needs: [retry-or-triage]`
        - `if: needs.retry-or-triage.outputs.action == 'recover' && needs.retry-or-triage.outputs.skip_fix_forward != 'true'`
        - Checks out with `persist-credentials: false` and sets up Android/Gradle (`.github/actions/setup-android-gradle`), Robolectric jars (`.github/actions/setup-robolectric`), and Bazel so the agent can run local verification commands.
        - Runs `scripts/ci/ci_collect_failure_context.sh` into `scratch/ci_failure_context/`.
        - Checks out new branch `bot-pr/ci-fix-forward-<short-sha>` from `origin/main`.
        - Invokes `google-github-actions/run-gemini-cli` with `GEMINI_API_KEY: ${{ secrets.GEMINI_API_KEY }}` and `.github/prompts/fix-forward-post-merge.md`.
        - Reads `scratch/fix_forward_result.json` and deterministically runs `//tools:format.check`, `bazel test --config=ci_pr --build_tests_only //...`, `actionlint`, `//js/checkers`, and (if Android/Gradle files changed) Gradle Java compilation:
          - If `status == "fixed"` and deterministic checks pass with staged changes: commits (`[LLM] Fix post-merge CI failure in <short-sha>`), pushes with `BOT_MASTER_RW_GITHUB_TOKEN`, and opens Fix-Forward PR (`ci-fix-forward`, `post-merge`) cross-linking any open Revert PR for `<short-sha>`.
          - Otherwise: resets working tree and opens a GitHub Issue (`ci-failure`, `post-merge`, `automated-rca`) containing the full root-cause analysis, attempted steps, failure reason, failed run URL, and link to any companion Revert PR.

---

### Phase 6: Legacy Workflow Transition

- Remove legacy `.github/workflows/checks.yml`, `codecov_android.yml`, and `codecov_bazel.yml` (direct cutover).
- Update `.github/actionlint.yaml` only if genuinely required (prefer fixing any `actionlint` warnings in the new workflows rather than adding ignores).

---

### Phase 7: Verification Checklist (Run Before Committing)

Run all of the following and ensure zero failures:

1. `bazel run //:format`
2. `bazel test //js/check_all_green/...`
3. `bazel test //...`
4. `bazel coverage --config=ci_pr --build_tests_only //...`
5. `bazel test --config=ci_merge_queue //...`
6. `bazel coverage --config=ci_post_merge --build_tests_only //...`
7. `bazel run @multitool//tools/actionlint:cwd -- -config-file "$PWD/.github/actionlint.yaml"`
8. `bazel run //js/checkers -- --root_dir "$PWD"`
9. Verify shell scripts with `bash -n scripts/ci/ci_auto_revert.sh scripts/ci/ci_collect_failure_context.sh` and confirm executable permissions (`chmod +x`).

---

### Phase 8: Post-PR Manual Admin Steps (Include in PR Description)

In the final PR description, include a clear checklist for repository maintainers:

- [ ] Add `GEMINI_API_KEY` secret in GitHub Repository Settings -> Secrets and variables -> Actions.
- [ ] Create labels if not already present: `ci:full`, `ci-revert`, `agent-resolved-revert`, `ci-fix-forward`, `ci-failure`, `post-merge`, `automated-rca`, `revert-conflict`, `needs-human`.
- [ ] Configure GitHub Ruleset for `main`: enable Merge Queue and set required checks to `pr-all-green` and `merge-queue-all-green`.
- [ ] Configure GitHub Ruleset for `release-branch-*-v*.*-r*`: require full pre-merge check (`pr-all-green`).
- [ ] After merging, let one green `ci-post-merge` cycle complete on `main` to seed Codecov carryforward baselines for all 5 flags.
