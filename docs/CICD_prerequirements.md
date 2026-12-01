# AnySoftKeyboard CI/CD Prerequisites

Complete these one-time repository and external service setup steps before enabling the new CI/CD pipeline on `main`.

---

## 1. Repository Secrets

Configure in **GitHub Repository Settings -> Secrets and variables -> Actions**:

| Secret                          | Required By                                                                                                            | Notes                                                                                                                                                                                                                       |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `HERMETIQ_CRED_HELPER`          | `ci-pr.yml`, `ci-merge-queue.yml`, `_full-verification.yml`, `ci-post-merge-recovery.yml`, `ci-intelligent-revert.yml` | Bazel remote/hermetic cache credential helper script                                                                                                                                                                        |
| `BOT_MASTER_RW_GITHUB_TOKEN`    | `ci-merge-queue.yml`, `ci-post-merge.yml`, `ci-post-merge-recovery.yml`, `ci-intelligent-revert.yml`                   | Write-scoped bot PAT with `contents: write`, `pull-requests: write`, `issues: write`, `actions: write`, and `workflow` scope (needed for `gh workflow run ci-intelligent-revert.yml` and triggering `ci-pr.yml` on bot PRs) |
| `BOT_MASTER_RW_GITHUB_USERNAME` | `ci-post-merge.yml` (`deploy-request`), `ci-post-merge-recovery.yml`, `ci-intelligent-revert.yml`                      | Bot GitHub username                                                                                                                                                                                                         |
| `GEMINI_2_5_FLASH_API_KEY`      | `ci-post-merge-recovery.yml`, `ci-intelligent-revert.yml`                                                              | Gemini API key for `google-github-actions/run-gemini-cli`                                                                                                                                                                   |

_(Existing deployment secrets used by `deploy.yml` remain unchanged.)_

---

## 2. Repository Labels

The workflows assume these labels already exist in **Issues -> Labels**:

| Label                   | Purpose                                                          |
| :---------------------- | :--------------------------------------------------------------- |
| `ci:full`               | Opt-in PR label to force `_full-verification.yml` pre-merge      |
| `ci-revert`             | Automated post-merge revert PR                                   |
| `agent-resolved-revert` | Revert PR whose merge conflicts were resolved by Gemini CLI      |
| `ci-fix-forward`        | Automated post-merge fix-forward PR                              |
| `ci-failure`            | Automated post-merge failure / RCA / loop-halted issue           |
| `post-merge`            | Issue or PR originating from Stage 3 post-merge failure recovery |
| `automated-rca`         | Root-cause analysis issue filed when fix-forward stops           |
| `revert-conflict`       | Issue filed when revert conflict resolution fails                |
| `needs-human`           | Issue filed when recovery loop guard halts automated recovery    |

---

## 3. Teams & Assignees

- Ensure the team **`@AnySoftKeyboard/maintainers`** exists and has repository access (PRs request review from `AnySoftKeyboard/maintainers` and recovery issues mention `@AnySoftKeyboard/maintainers`).
- Recovery issues and PRs are assigned to GitHub user **`menny`** (ensure `menny` has write/triage access so GitHub accepts `--assignee menny`).

---

## 4. GitHub Repository Rulesets

1. **`main` Branch Protection + Merge Queue**
   - Target: Default branch (`main`).
   - Require a pull request with required approvals before merging.
   - Enable **Merge Queue**:
     - Build concurrency: `5`
     - PRs per merge group: `1` to `5`
     - Status check timeout: `30 minutes`
   - Required status check:
     - `ci-all-green` (reported by `ci-pr.yml` on `pull_request` and `ci-merge-queue.yml` on `merge_group`)

2. **Release Branches (`release-branch-*-v*.*-r*`)**
   - Target: `refs/heads/release-branch-*-v*.*-r*`.
   - Require a pull request with required approvals before merging.
   - Required status check: `ci-all-green` (runs `_full-verification.yml` pre-merge).
   - Merge queue disabled.

---

## 5. Codecov Carryforward Baseline

- Ensure Codecov GitHub App / integration is active on the repository and reads root `codecov.yml`.
- Immediately after merging the pipeline PR, allow **one green `ci-post-merge.yml` run on `main`** to complete so Codecov records baseline reports for all five carryforward flags (`tooling-unit-test`, `android-ime`, `android-addons`, `android-all-sdks`, `android-all-addons`).
