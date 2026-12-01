#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 3 ]]; then
  echo "Usage: $0 <run_id> <failing_sha> <output_dir>" >&2
  exit 1
fi

RUN_ID="$1"
FAILING_SHA="$2"
OUTPUT_DIR="$3"

mkdir -p "${OUTPUT_DIR}/artifacts"

REPO="${GITHUB_REPOSITORY:-}"
if [[ -z "${REPO}" ]]; then
  REPO="$(gh repo view --json nameWithOwner -q .nameWithOwner)"
fi

echo "Collecting failure context for run ${RUN_ID}, commit ${FAILING_SHA} in ${REPO}..."

# 1. Failed jobs metadata
if ! gh api "repos/${REPO}/actions/runs/${RUN_ID}/jobs?per_page=100" \
  --jq '[.jobs[] | select(.conclusion == "failure" or .conclusion == "timed_out") | {id, name, conclusion, html_url, started_at, completed_at, failed_steps: [.steps[] | select(.conclusion == "failure") | {name, number}]}]' \
  > "${OUTPUT_DIR}/failed_jobs.json"; then
  echo "[]" > "${OUTPUT_DIR}/failed_jobs.json"
fi

# 2. Failed job logs (last 1500 lines, capped at ~60 KB)
RAW_LOG_FILE="$(mktemp)"
trap 'rm -f "${RAW_LOG_FILE}"' EXIT
if gh run view "${RUN_ID}" --repo "${REPO}" --log-failed > "${RAW_LOG_FILE}" 2>/dev/null; then
  tail -n 1500 "${RAW_LOG_FILE}" | tail -c 61440 > "${OUTPUT_DIR}/failed_logs.txt" || true
else
  echo "Unable to fetch failed logs for run ${RUN_ID}." > "${OUTPUT_DIR}/failed_logs.txt"
fi

# 3. Best-effort download of test/lint/checkstyle artifacts
gh run download "${RUN_ID}" --repo "${REPO}" --dir "${OUTPUT_DIR}/artifacts" >/dev/null 2>&1 || true

# 4. Commit metadata and diff (diff capped at ~40 KB)
if git cat-file -e "${FAILING_SHA}^{commit}" 2>/dev/null; then
  git show --stat --format=fuller "${FAILING_SHA}" > "${OUTPUT_DIR}/commit_meta.txt"
  FULL_DIFF_SIZE=$(git show "${FAILING_SHA}" | wc -c | tr -d ' ')
  if [[ "${FULL_DIFF_SIZE}" -gt 40960 ]]; then
    git show "${FAILING_SHA}" | head -c 40960 > "${OUTPUT_DIR}/commit_diff.patch"
    printf '\n\n... [diff truncated from %s bytes to 40960 bytes] ...\n' "${FULL_DIFF_SIZE}" >> "${OUTPUT_DIR}/commit_diff.patch"
  else
    git show "${FAILING_SHA}" > "${OUTPUT_DIR}/commit_diff.patch"
  fi
else
  echo "Commit ${FAILING_SHA} not available locally." > "${OUTPUT_DIR}/commit_meta.txt"
  echo "Commit ${FAILING_SHA} not available locally." > "${OUTPUT_DIR}/commit_diff.patch"
fi

echo "Failure context written to ${OUTPUT_DIR}."
