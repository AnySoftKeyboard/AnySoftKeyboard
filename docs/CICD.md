# AnySoftKeyboard CI/CD Pipeline

## 1. Overview

AnySoftKeyboard's CI/CD system is organized into **four sequential stages** plus an **automated post-merge failure recovery workflow**, balancing fast developer feedback on pull requests with comprehensive verification before deployment:

1. **Stage 1 — Pre-Merge PR CI (`ci-pr.yml`)**: Fast, affected-scope verification on pull requests to ensure code quality and guarantee that the next developer can safely build on top of the change once merged.
2. **Stage 2 — Merge Queue (`ci-merge-queue.yml`)**: Native GitHub Merge Queue (`merge_group`) verification ensuring conflict-free, repo-wide API and build compatibility immediately before landing on `main`.
3. **Stage 3 — Post-Merge Verification (`ci-post-merge.yml`)**: Comprehensive verification on `main` (full test matrix with Jacoco & Bazel coverage, all Android Lint variants, and all release/canary `deploy-dry-run` bundling shards).
4. **Stage 4 — Continuous Deployment (`deploy.yml`)**: Play Store and GitHub Release deployment pipeline, triggered via `.github/actions/deploy-request` **only** after Stage 3 succeeds.
5. **Post-Merge Failure Recovery (`ci-post-merge-recovery.yml`)**: When Stage 3 fails on `main`, automatically retries failed jobs once; if still failing, launches two parallel recovery tracks:
   - **Auto-Revert PR** — deterministic `git revert` script, falling back to Gemini CLI Agent on merge conflict; opened for human review.
   - **Fix-Forward PR / Root-Cause Issue** — collects logs and reports, invokes Gemini CLI Agent to diagnose, fix, and verify; opens a Fix-Forward PR if resolved, or files a detailed GitHub Issue if unable to fix.

> **Release Branches (`release-branch-*-v*.*-r*`)**: Pull requests targeting release branches are strictly gated pre-merge with the full verification suite and do **not** use the Merge Queue or automated post-merge revert/fix-forward recovery. Pushes to release branches run `deploy-request` and the automated `merge-to-main` pull request workflow.

---

## 2. End-to-End Pipeline Architecture

```mermaid
flowchart TD
    PR["Pull Request Opened / Updated"] --> Detect["Stage 1: ci-pr.yml<br/>Zero-Checkout 2-Bucket Scope Detection (gh api)"]
    Detect --> PRChecks["Fast PR Checks<br/>Bazel (--config=ci_pr) w/ Coverage + Format + Checkstyle +<br/>Affected LintDebug + Affected Unit Tests w/ Jacoco & Carryforward Codecov"]
    PRChecks --> PRGate["Required Check:<br/>ci-all-green"]

    PRGate -->|"Approved + Enqueued"| MQ["Stage 2: ci-merge-queue.yml<br/>GitHub Native Merge Queue (merge_group)"]
    MQ --> MQChecks["Repo-Wide Integration Checks<br/>Bazel Build + --config=ci_merge_queue + //js/checkers +<br/>Format + Gradle Compile & assembleDebug"]
    MQChecks --> MQGate["Required Check:<br/>ci-all-green"]

    MQGate -->|"Failed"| MQEvict["PR Evicted from Queue<br/>PR Remains Open + Bot Failure Comment"]
    MQGate -->|"Passed -> Merged to main"| PostMerge["Stage 3: ci-post-merge.yml<br/>Full Verification on main"]

    PostMerge --> FullSuite["Full Suite<br/>Bazel Coverage (--config=ci_post_merge) + All 4 Lint Variants +<br/>All 7 Test Shards w/ Jacoco + All 4 deploy-dry-run Shards"]
    FullSuite --> PMGate["post-merge-all-green"]

    PMGate -->|"Passed"| CD["Stage 4: deploy-request -> deploy.yml<br/>Play Store & GitHub Release CD"]
    PMGate -->|"Failed (attempt 1)"| Retry["Auto-Retry Failed Jobs Once"]
    Retry -->|"Passed"| CD
    Retry -->|"Failed (attempt >= 2)"| Recovery["ci-post-merge-recovery.yml"]

    Recovery --> TrackA["Track A: Auto-Revert<br/>git revert script -> Gemini CLI on conflict<br/>Open Revert PR for human review"]
    Recovery --> TrackB["Track B: Fix-Forward<br/>Collect logs/reports -> Gemini CLI diagnose & fix"]
    TrackB -->|"Fixed & Verified"| FixPR["Open Fix-Forward PR<br/>Linked to Revert PR"]
    TrackB -->|"Unable to Fix"| RCAIssue["Create GitHub Issue<br/>Root-Cause Analysis + Failure Details"]
```

---

## 3. Check Allocation Matrix

| Check / Job                                                                                                                             | Stage 1: PR (`ci-pr.yml`)                                                              | Stage 2: Merge Queue (`ci-merge-queue.yml`)       | Stage 3: Post-Merge (`ci-post-merge.yml`)                             | Release Branch PRs                     |
| :-------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------- | :------------------------------------------------ | :-------------------------------------------------------------------- | :------------------------------------- |
| **Bazel `query` & `build //...`**                                                                                                       | Yes                                                                                    | Yes                                               | Yes                                                                   | Yes                                    |
| **Bazel tests (tag-filtered via `.bazelrc`)**                                                                                           | `--config=ci_pr` (excludes `ci:postmerge`) w/ coverage + Codecov (`tooling-unit-test`) | `--config=ci_merge_queue` (`ci:merge_queue` only) | `--config=ci_post_merge` (all non-manual tests w/ coverage + Codecov) | `--config=ci_post_merge` (w/ coverage) |
| **Bazel `//js/checkers`, `actionlint`, `//tools:format.check`**                                                                         | Yes                                                                                    | Yes                                               | Yes                                                                   | Yes                                    |
| **Bazel binary smoke tests (`-h`)**                                                                                                     | No                                                                                     | No                                                | Yes                                                                   | Yes                                    |
| **Static checks (`tasks`, `checkstyleMain`; `generatePacksMarkDown` runs in `packs_md_update.yml`)**                                    | If Android/Gradle changed (`run_ime` or `run_addons`)                                  | No                                                | Yes                                                                   | Yes                                    |
| **Android Lint: `:ime:app:lintDebug`**                                                                                                  | If Android/Gradle changed (`run_ime` or `run_addons`)                                  | No                                                | Yes                                                                   | Yes                                    |
| **Android Lint: `lintCanary`, `lintRelease`, `lintAllAddOns`**                                                                          | No                                                                                     | No                                                | Yes                                                                   | Yes                                    |
| **Gradle Compile / Type-Check (`compileJava`, `compileTestJava`, `compileDebug*`, `assembleDebug`)**                                    | Implicit via tests/lint                                                                | Yes (Java, `:ime:app`, `:api`, `:addons:base`)    | Implicit via full suite                                               | Implicit via full suite                |
| **Unit Tests: `non_app`, `app`, `addons_0/1/2` w/ Jacoco + Carryforward Codecov**                                                       | Affected buckets (`run_ime` -> `non_app`, `app`; `run_addons` -> `addons_0/1/2`)       | No                                                | Covered by full matrix                                                | Covered by full matrix                 |
| **Unit Tests: Full 7 shards (`addons_0/1/2`, `app`, `app_all_sdks`, `app_all_addons`, `non_app`) + Jacoco + Codecov**                   | Only with `ci:full` label                                                              | No                                                | Yes                                                                   | Yes                                    |
| **Release Bundling: `deploy-dry-run` (4 shards: logos, `assembleRelease`, `bundleRelease`, `signDebugBundle`, Play resources, canary)** | No                                                                                     | No                                                | Yes                                                                   | Yes                                    |
| **Aggregate Gate (inline `jq` on `needs`)**                                                                                             | `ci-all-green`                                                                         | `ci-all-green`                                    | `post-merge-all-green`                                                | `ci-all-green` (full verification)     |
| **CD Trigger (`deploy-request`)**                                                                                                       | No                                                                                     | No                                                | Yes (on green push)                                                   | Yes (on green push)                    |
| **Release `merge-to-main` Bot PR**                                                                                                      | No                                                                                     | No                                                | Only on `release-branch-*` push                                       | Only on `release-branch-*` push        |

### Rationale for Each Stage

- **Pre-Merge PR (`ci-pr.yml`)**: Optimized for fast iteration without sacrificing coverage visibility. Skipping `app_all_sdks`, `app_all_addons`, release/canary lints, `ci:postmerge` Bazel tests, and `deploy-dry-run` keeps feedback loops short while running affected unit tests with Jacoco + Codecov carryforward flags (`patch` diff coverage and speculative `project` coverage vs `main`).
- **Merge Queue (`ci-merge-queue.yml`)**: When independent PRs pass Stage 1 against an older `main`, cross-PR regressions often appear as broken Java/Kotlin compilation, broken Bazel targets, formatting issues, or duplicate addon IDs. Running `bazel build //...`, `--config=ci_merge_queue`, `//js/checkers`, `format.check`, `actionlint`, and repo-wide Java/Android debug compilation (`:ime:app`, `:api`, `:addons:base`, pure-Java modules) catches these on the speculative merge commit before landing on `main`, while full `allAddOns`/release/lint verification runs in Stage 3.
- **Post-Merge (`ci-post-merge.yml`)**: Acts as the authoritative release gate before CD. Every merged commit must pass the full 7-shard unit test matrix (including all-SDK and all-addons suites), coverage reporting, all 4 Android Lint variants, all Bazel tests (including `ci:postmerge`), and all 4 `deploy-dry-run` release/canary bundling shards.

---

## 4. Bazel Test Filtering by Phase (`tags`)

Bazel tests are organically assigned to CI phases using target `tags` and named `.bazelrc` configurations, avoiding hardcoded target lists in workflow YAML.

### Tag Taxonomy

| Tag                           | Meaning                                                         | Runs In                                                                    |
| :---------------------------- | :-------------------------------------------------------------- | :------------------------------------------------------------------------- |
| _(untagged)_ or `ci:premerge` | Standard fast unit tests (default for all new tests)            | PR (`ci_pr`), Post-Merge (`ci_post_merge`)                                 |
| `ci:merge_queue`              | Fast repo-wide contract, API, or build-integrity tests          | PR (`ci_pr`), Merge Queue (`ci_merge_queue`), Post-Merge (`ci_post_merge`) |
| `ci:postmerge`                | Heavy, slow, integration, or end-to-end tests deferred from PRs | Post-Merge (`ci_post_merge`) & Release Branch PRs only                     |
| `manual`                      | Bazel built-in tag for tests only run explicitly by target path | Never run via `//...`                                                      |

### `.bazelrc` Configurations

```text
# CI phase test filtering
test:ci_pr --test_tag_filters=-ci:postmerge,-manual
test:ci_merge_queue --test_tag_filters=ci:merge_queue,-manual
test:ci_post_merge --test_tag_filters=-manual
```

### Usage in Rules & Macros

- `js/ts_test.bzl` (`ts_test(...)`), `js/ts.bzl` (`eslint_test` inside `ts_library(...)`), and `tools/java.bzl` (`java_junit5_test(...)`) enforce default CI phase tags (`ci:premerge` for `small`/`medium`, `ci:postmerge` for `large`/`enormous`) unless overridden via `tags = [...]`.
- At least one fast contract test (e.g., `//js/checkers:unique_addon_id_tests`) carries `tags = ["ci:merge_queue"]` so `bazel test --config=ci_merge_queue //...` always matches at least one target and does not exit with Bazel's code `4` (no tests found).

---

## 5. Stage 1 Technical Details: Pre-Merge PR (`ci-pr.yml`)

### Triggers & Concurrency

- Triggers on `pull_request` (all branches; types: `opened`, `synchronize`, `reopened` so unrelated label changes do not cancel running checks).
- Concurrency group: `ci-pr-${{ github.event.pull_request.number }}` with `cancel-in-progress: true` so new pushes cancel superseded PR runs immediately.

### Coarse Two-Bucket Scope Detection (Zero-Checkout `gh api`)

For non-release-branch PRs without the `ci:full` label, a lightweight `detect-scope` job fetches changed filenames via `gh api --paginate "repos/${REPO}/pulls/${PR_NUM}/files"` (with no git checkout) and outputs:

| Output                | Trigger Conditions                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| :-------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `run_ime`             | Any change under `ime/`, `api/`, `junit-sharding/`, `addons/base/`, `addons/languages/english/`, or shared CI/build files (`build.gradle*`, `settings.gradle*`, `gradle.properties`, `.java-version`, `gradle/`, `buildSrc/`, `config/`, `scripts/ci/`, `scripts/*robolectric*`, `scripts/modules_sharder.py`, `ci-pr.yml`, `_full-verification.yml`, `.github/actions/{setup-android-gradle,setup-robolectric,collect-reports,test-shard-run}/`). |
| `run_addons`          | Any change under `addons/`, `api/`, `ime/base/`, `ime/base-rx/`, `ime/base-test/`, `ime/pixel/`, `junit-sharding/`, or the shared CI/build files above.                                                                                                                                                                                                                                                                                            |
| `has_android_changes` | `true` if `run_ime == 'true'` or `run_addons == 'true'` (controls `static-checks`, `lint-debug`, `robolectric-jars`, and `tests`).                                                                                                                                                                                                                                                                                                                 |
| `test_shards`         | `["non_app", "app"]` when `run_ime` is `true`, plus `["addons_0", "addons_1", "addons_2"]` when `run_addons` is `true` (or `[]` if neither).                                                                                                                                                                                                                                                                                                       |

- **Always-on Bazel**: `bazel` runs on every PR via `bazel coverage --config=ci_pr --build_tests_only //...`, relying on Hermetiq + Bazel disk/repository caches and uploading `tooling-unit-test` coverage to Codecov.
- **Full-suite override**: PRs targeting `release-branch-*-v*.*-r*` or carrying the `ci:full` label skip `detect-scope` and the fast PR jobs and invoke reusable `.github/workflows/_full-verification.yml` directly via GitHub `if:` expressions.
- **Safe fallback**: If `gh api` fails or a PR hits the 3,000-file PR files cap, `detect-scope` sets both `run_ime=true` and `run_addons=true`.

### Codecov Carryforward Coverage (`codecov.yml`)

Root `codecov.yml` enables `carryforward: true` across five granular flags (`tooling-unit-test`, `android-ime`, `android-addons`, `android-all-sdks`, `android-all-addons`) with `flag_coverage_not_uploaded_behavior: pass`:

- `patch` status checks measure diff coverage strictly on the PR's changed lines.
- `project` status checks combine the PR's newly uploaded flag report(s) with carried-forward baselines from `main` for any skipped flags, reporting speculative full-repo coverage without requiring all 7 shards to run on every PR.

### Aggregate Gate (`ci-all-green`)

- Depends on all Stage 1 jobs (`if: always()`).
- Runs an inline `jq` allow-list check on `${{ toJSON(needs) }}`, which treats `success` and `skipped` as passing and fails on any other result (`failure`, `cancelled`, or missing/unknown).
- Exposes a single stable required check (`ci-all-green`) to GitHub Rulesets across both `pull_request` (`ci-pr.yml`) and `merge_group` (`ci-merge-queue.yml`), regardless of which affected shards ran.

---

## 6. Stage 2 Technical Details: Merge Queue (`ci-merge-queue.yml`)

### Mechanism: GitHub Native Merge Queue

- Trigger:
  ```yaml
  on:
    merge_group:
      types: [checks_requested]
  ```
- GitHub creates a speculative merge commit (`gh-readonly-queue/main/pr-<NUMBER>-<SHA>`) combining `main` with queued PR(s), catching git merge conflicts before CI starts.
- **PR Stays Open on Failure**: In GitHub's native Merge Queue, a PR is never closed until the merge group passes. If `ci-all-green` fails or a conflict occurs, GitHub evicts the PR from the queue and keeps it **open** so the author can fix and re-enqueue.

### Jobs in `ci-merge-queue.yml`

1. **`bazel-build`**:
   - Runs `bazel build //...`, `bazel test --config=ci_merge_queue //...`, `bazel run //js/checkers -- --root_dir "${{ github.workspace }}"`, `bazel run //tools:format.check`, and `actionlint`.
2. **`android-compile`**:
   - Uses `.github/actions/setup-android-gradle` (JDK 21, Android SDK, NDK, Gradle cache).
   - Runs pure-Java and Android debug compilation/assembly without executing Robolectric or release R8 bundling:
     - `./gradlew --stacktrace compileJava compileTestJava compileDebugJavaWithJavac compileDebugUnitTestJavaWithJavac :ime:app:assembleDebug :api:assembleDebug :addons:base:assembleDebug`
3. **`ci-all-green`**:
   - Aggregate gate via inline `jq` check on `${{ toJSON(needs) }}` (checking out the repo only `if: failure()` to notify evicted PRs). Shares the `ci-all-green` check name with `ci-pr.yml` so the single `ci-all-green` required check gates both PRs and the `main` Ruleset merge queue.

### Eviction Notification

- When `ci-all-green` fails on a `merge_group` run, a failure-handler step extracts PR number(s) from `${{ github.ref_name }}` and resolves PRs associated with commits in `merge_group.base_sha..HEAD` via `commits/{sha}/pulls`, then posts a comment confirming the PR was evicted and remains **open**, with a direct link to the failed run.

---

## 7. Stage 3 & Stage 4 Technical Details: Post-Merge (`ci-post-merge.yml`) & CD (`deploy.yml`)

### Triggers & Concurrency

- Triggers on `push` to `main` and `release-branch-*-v*.*-r*` (ignoring `deployment/halt_deployment_marker`), plus `workflow_dispatch`.
- **No `cancel-in-progress`**: Every push to `main` completes verification so any failing commit is accurately identified and recovered rather than silently cancelled by a subsequent merge.

### Jobs in `ci-post-merge.yml` (via reusable `.github/workflows/_full-verification.yml`)

`ci-post-merge.yml` invokes `.github/workflows/_full-verification.yml` (shared with `ci:full` and release-branch PRs in `ci-pr.yml`), which runs:

1. `bazel` — `query`, `build`, `bazel coverage --config=ci_post_merge --build_tests_only //...`, `//js/checkers`, `actionlint`, `//tools:format.check`, binary smoke tests (`-h`), and Codecov upload (`tooling-unit-test`).
2. `static-checks` — `./gradlew tasks`, `checkstyleMain`, checkstyle report upload (`generatePacksMarkDown` runs separately in `.github/workflows/packs_md_update.yml`).
3. `linters` — all 4 variants (`lintDebug`, `lintCanary`, `lintRelease`, `lintAllAddOns`), OOM check, lint report upload.
4. `robolectric-jars` — cache/download Robolectric jars.
5. `tests` — full 7-shard matrix (`addons_0`, `addons_1`, `addons_2`, `app`, `app_all_sdks`, `app_all_addons`, `non_app`) with Jacoco coverage, Codecov uploads (`android-addons`, `android-ime`, `android-all-sdks`, `android-all-addons`), and test report artifacts.
6. `deploy-dry-run` — full 4-shard matrix (`binaries_0`, `binaries_1`, `binaries_2`, `app`) with ImageMagick logos, `assembleRelease`, `bundleRelease`, `signDebugBundle`, `generateReleasePlayResources`, and canary builds.
7. `full-verification-all-green` — internal reusable-workflow gate (inline `jq` on `needs`).

`ci-post-merge.yml` then gates downstream CD steps on `post-merge-all-green`:

8. `post-merge-all-green` — aggregate gate (inline `jq` on `needs`) checking `full-verification`.
9. `deploy-request` (`needs: [post-merge-all-green]`, `if: github.event_name == 'push'`) — invokes `./.github/actions/deploy-request` (`deploy_mode: force_new`), emitting GitHub Deployments that trigger `.github/workflows/deploy.yml`.
10. `merge-to-main` (`needs: [post-merge-all-green]`, `if: github.event_name == 'push' && startsWith(github.ref, 'refs/heads/release-branch-')`) — merges release branch commits back to `main` via bot PR.

---

## 8. Automated Post-Merge Failure Recovery (`ci-post-merge-recovery.yml`)

### Trigger & Guardrails

- Triggered by `workflow_run` on `ci-post-merge` completion when:
  - `github.event.workflow_run.conclusion == 'failure'`
  - `github.event.workflow_run.head_branch == 'main'`
  - `github.event.workflow_run.event == 'push'`

### Step 0: Automatic Single Retry (Flake Filter)

- If `github.event.workflow_run.run_attempt == 1`, calls `POST /repos/{owner}/{repo}/actions/runs/{run_id}/rerun-failed-jobs` using `BOT_MASTER_RW_GITHUB_TOKEN` and exits.
- If the retry passes, `deploy-request` executes normally and no recovery PRs are opened.
- If `run_attempt >= 2` and still failing, proceeds to triage and parallel recovery.

### Loop & Deduplication Guardrails (`scripts/ci/ci_recovery.py`)

A `retry-or-triage` job calls `scripts/ci/ci_recovery.py triage` on the failing commit (`head_sha`):

1. **Revert/Bot Loop & Blame Guard**: If the failing commit message starts with `Revert "` or originates from a recovery bot branch (`bot-pr/ci-revert-` / `bot-pr/ci-fix-forward-`), recovery stops immediately and files a high-priority GitHub Issue (`ci-failure`, `post-merge`, `needs-human`, assigned to `menny`, mentioning `@AnySoftKeyboard/maintainers`). If the parent commit on `main` already failed `ci-post-merge`, `auto-revert` is skipped (`skip_revert=true`) so subsequent commits are not falsely reverted.
2. **Idempotency Guard**: Skips creating a duplicate Revert PR or Fix-Forward PR if an open PR already exists for `bot-pr/ci-revert-<short-sha>` or `bot-pr/ci-fix-forward-<short-sha>`.

### Track A: Auto-Revert PR (`auto-revert` & `ci-intelligent-revert.yml`)

Runs in parallel with Track B (checks out with `persist-credentials: false`; `BOT_MASTER_RW_GITHUB_TOKEN` is only supplied to the final `git push` / `gh` calls):

1. Checks out `main` (`fetch-depth: 0`) and creates `bot-pr/ci-revert-<short-sha>`.
2. Runs `scripts/ci/ci_auto_revert.sh <failing_sha>`:
   - Uses `git revert -m 1 --no-edit <sha>` for merge commits and `git revert --no-edit <sha>` for regular commits.
   - **Clean revert**: `scripts/ci/ci_recovery.py publish-revert` pushes the branch and opens a PR targeting `main` titled `Revert "<original subject>" (post-merge CI failure)` with links to the failed run, failing jobs, and original PR/commit, requesting review from `@AnySoftKeyboard/maintainers` and assigning `menny` (labels: `ci-revert`, `post-merge`). Opened for human review/approval; never auto-merged.
   - **Conflict fallback (`.github/workflows/ci-intelligent-revert.yml`)**: If `git revert` hits merge conflicts, `ci_recovery.py dispatch-intelligent-revert` triggers `.github/workflows/ci-intelligent-revert.yml` (`workflow_dispatch`), which sets up Bazel + Android/Gradle, invokes `google-github-actions/run-gemini-cli` with `.github/prompts/resolve-revert-conflict.md` to resolve conflicts while preserving subsequent commits, and calls `ci_recovery.py handle-intelligent-revert` to either open the Revert PR with label `agent-resolved-revert` or file a GitHub Issue (`ci-failure`, `revert-conflict`, assigned to `menny`, mentioning `@AnySoftKeyboard/maintainers`).

### Track B: Fix-Forward PR or Root-Cause Issue (`fix-forward`)

Runs in parallel with Track A (checks out with `persist-credentials: false` and sets up Android/Gradle, Robolectric jars, and Bazel):

1. **Collect Failure Context (`scripts/ci/ci_collect_failure_context.sh`)**:
   - Collects failed job metadata, truncated failed job logs (`gh run view <run_id> --log-failed`), uploaded test/lint/checkstyle artifacts, and `git show <failing_sha>` into `.ci-recovery/ci_failure_context/`.
2. **Invoke Gemini CLI Agent (`google-github-actions/run-gemini-cli`)**:
   - On branch `bot-pr/ci-fix-forward-<short-sha>`, runs with `.github/prompts/fix-forward-post-merge.md` to read `AGENTS.md` and failure context, identify root cause, implement a minimal fix, verify locally with the failing Gradle/Bazel command + `bazel run //:format`, and emit `.ci-recovery/fix_forward_result.json`:
     ```json
     {
       "status": "fixed" | "unfixed",
       "summary": "Short one-line summary",
       "root_cause": "Detailed markdown root-cause analysis",
       "changes_made": "What was changed and why (or what was attempted)",
       "verification": "Commands run and their outcomes",
       "failure_reason": "Why it could not be fixed (when status is unfixed)"
     }
     ```
3. **Deterministic Verification & Outcome Handling (`scripts/ci/ci_recovery.py handle-fix-forward`)**:
   - **`status == "fixed"` with verified diff**: Deterministically runs `//tools:format.check`, `bazel test --config=ci_pr --build_tests_only //...`, `actionlint`, `//js/checkers`, and (if Android/Gradle files changed) Gradle Java compilation; if verified, commits (`[LLM] Fix post-merge CI failure in <short-sha>`), pushes with `BOT_MASTER_RW_GITHUB_TOKEN`, and opens a Fix-Forward PR (`ci-fix-forward`, `post-merge`, reviewer `@AnySoftKeyboard/maintainers`, assignee `menny`) cross-linking any companion Revert PR.
   - **`status == "unfixed"` (or agent error / verification failure / no diff)**: Resets working tree and files a GitHub Issue (`ci-failure`, `post-merge`, `automated-rca`, assigned to `menny`, mentioning `@AnySoftKeyboard/maintainers`) containing the failing SHA, original PR link, failed workflow run URL, root-cause analysis, attempted fixes, why it failed to fix, and a link to any companion Revert PR.

---

## 9. Shared Infrastructure, Secrets & Permissions

### Shared Composite Action: `.github/actions/setup-android-gradle`

Encapsulates Temurin JDK (read from `.java-version`), `android-actions/setup-android@v4`, NDK (read from `gradle/libs.versions.toml` `[versions].ndk`), `gradle/actions/setup-gradle@v5`, `./scripts/ci/ci_setup.sh`, and optional ImageMagick installation (`install-imagemagick` input) so all Android jobs across PR, Merge Queue, Post-Merge, and Recovery share a single setup definition synced with Gradle's toolchain versions.

### Secrets

| Secret                          | Used By                                                              | Purpose                                                                                                              |
| :------------------------------ | :------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------- |
| `HERMETIQ_CRED_HELPER`          | PR, Merge Queue, Post-Merge, Recovery                                | Bazel remote/hermetic cache authentication                                                                           |
| `BOT_MASTER_RW_GITHUB_TOKEN`    | Merge Queue, Post-Merge, Recovery                                    | Eviction comments, `deploy-request`, `merge-to-main`, rerunning failed jobs, opening Revert/Fix-Forward PRs & Issues |
| `BOT_MASTER_RW_GITHUB_USERNAME` | Post-Merge, Recovery                                                 | `deploy-request`, `git push` authentication for Revert/Fix-Forward PRs                                               |
| `GEMINI_2_5_FLASH_API_KEY`      | Recovery (`ci-post-merge-recovery.yml`, `ci-intelligent-revert.yml`) | Authentication for `google-github-actions/run-gemini-cli`                                                            |

### Least-Privilege Workflow Permissions

- `ci-pr.yml`: `contents: read`.
- `ci-merge-queue.yml`: `contents: read` (eviction comments use `BOT_MASTER_RW_GITHUB_TOKEN` only on failure).
- `ci-post-merge.yml`: `contents: read` (elevated operations use `BOT_MASTER_RW_GITHUB_TOKEN` only in `deploy-request` and `merge-to-main`).
- `ci-post-merge-recovery.yml`: `contents: write`, `pull-requests: write`, `issues: write`, `actions: write`.
- `ci-intelligent-revert.yml`: `contents: write`, `pull-requests: write`, `issues: write`.

### Required Repository Labels & Prerequisites

See `docs/CICD_prerequirements.md` for all one-time admin prerequisites (secrets, rulesets, Codecov baseline, team/assignee setup, and the required labels `ci:full`, `ci-revert`, `agent-resolved-revert`, `ci-fix-forward`, `ci-failure`, `post-merge`, `automated-rca`, `revert-conflict`, `needs-human`). Recovery workflows assume these labels already exist.

---

## 10. GitHub Repository Rulesets

1. **Ruleset: `main` Branch Protection + Merge Queue**
   - Target: Default branch (`main`).
   - Require a pull request with required approvals before merging.
   - **Require merge queue**:
     - Build concurrency: `5`.
     - PRs per merge group: `1` to `5`.
     - Status check timeout: `30 minutes`.
   - **Required status check**:
     - `ci-all-green` (reported by `ci-pr.yml` on `pull_request` and `ci-merge-queue.yml` on `merge_group`)
2. **Ruleset: Release Branches (`release-branch-*-v*.*-r*`)**
   - Target: `refs/heads/release-branch-*-v*.*-r*`.
   - Require a pull request with required approvals before merging.
   - **Required status check**: `ci-all-green` (executes full verification suite on release-branch PRs).
   - No merge queue.
