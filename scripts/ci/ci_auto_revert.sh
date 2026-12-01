#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <failing_sha> <revert_branch>" >&2
  exit 1
fi

FAILING_SHA="$1"
REVERT_BRANCH="$2"

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "Error: must be run inside a git repository." >&2
  exit 1
fi

if ! git diff --quiet || ! git diff --cached --quiet; then
  echo "Error: working tree is not clean." >&2
  exit 1
fi

git fetch origin main --quiet || {
  echo "Error: failed to fetch origin/main." >&2
  exit 1
}

if ! git cat-file -e "${FAILING_SHA}^{commit}" 2>/dev/null; then
  git fetch origin "${FAILING_SHA}" --quiet || {
    echo "Error: failing commit ${FAILING_SHA} not found." >&2
    exit 1
  }
fi

git checkout -B "${REVERT_BRANCH}" origin/main

PARENT_COUNT=$(git rev-list --parents -n 1 "${FAILING_SHA}" | awk '{print NF}')
REVERT_ARGS=(--no-edit)
if [[ "${PARENT_COUNT}" -gt 2 ]]; then
  REVERT_ARGS=(-m 1 --no-edit)
fi

set +e
git revert "${REVERT_ARGS[@]}" "${FAILING_SHA}"
REVERT_STATUS=$?
set -e

if [[ "${REVERT_STATUS}" -eq 0 ]]; then
  echo "Cleanly reverted ${FAILING_SHA} on branch ${REVERT_BRANCH}."
  exit 0
fi

if [[ -n "$(git diff --name-only --diff-filter=U)" ]] || [[ -f "$(git rev-parse --git-path REVERT_HEAD)" ]]; then
  echo "git revert hit merge conflicts on ${FAILING_SHA}; leaving conflict markers for resolution."
  exit 2
fi

echo "Unexpected git revert failure (exit ${REVERT_STATUS}) on ${FAILING_SHA}." >&2
exit 1
