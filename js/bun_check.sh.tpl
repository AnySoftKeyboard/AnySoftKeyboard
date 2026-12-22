#!/bin/sh
set -eu

if [ -n "${RUNFILES_DIR:-}" ]; then
  RF="${RUNFILES_DIR}"
elif [ -d "$0.runfiles" ]; then
  RF="$0.runfiles"
else
  echo "error: runfiles directory not found for $0" >&2
  exit 1
fi

case "${RF}" in
  /*) ;;
  *) RF="$(pwd)/${RF}" ;;
esac

BUN_BIN="${RF}/@@BUN_RLOCATION@@"
cd "${BAZEL_BINDIR:-.}"
exec "${BUN_BIN}" check "$@"
