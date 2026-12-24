#!/usr/bin/env bash
# Verifies that the Node.js version in .nvmrc, which Bazel also reads, is inside
# the engines.node range of package.json.
#
# Usage: nodejs_version_sync_test.sh <.nvmrc> <package.json>
set -euo pipefail

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

nvmrc="$1"
package_json="$2"

version="$(tr -d 'v[:space:]' <"${nvmrc}")"
# Only the caret form (^x.y.z) is supported: same major, and not lower.
minimum="$(sed -nE 's/.*"node": *"\^([0-9]+\.[0-9]+\.[0-9]+)".*/\1/p' "${package_json}")"
[[ "${version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] ||
  fail "${nvmrc} must hold an exact x.y.z version, got '${version}'"
[[ -n "${minimum}" ]] || fail "no engines.node range of the form ^x.y.z in ${package_json}"
lowest="$(printf '%s\n%s\n' "${minimum}" "${version}" | sort -V | head -n 1)"
[[ "${version%%.*}" == "${minimum%%.*}" && "${lowest}" == "${minimum}" ]] ||
  fail "Node.js ${version} in ${nvmrc} is outside ^${minimum} in ${package_json}"

echo "PASS: nodejs ${version}"
