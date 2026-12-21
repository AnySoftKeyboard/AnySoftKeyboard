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

is_check=0
for arg in "$@"; do
  if [ "${arg}" = "--noEmit" ]; then
    is_check=1
    break
  fi
done

if [ "${is_check}" -eq 1 ]; then
  BUN_BIN="${RF}/@@BUN_RLOCATION@@"
  cd "${BAZEL_BINDIR:-.}"
  exec "${BUN_BIN}" check "$@"
else
  TSC_BIN="${RF}/@@TSC_RLOCATION@@"
  export RUNFILES_DIR="${RF}"
  export JS_BINARY__RUNFILES="${RF}"
  exec "${TSC_BIN}" "$@"
fi
