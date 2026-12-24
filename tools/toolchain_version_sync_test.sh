#!/usr/bin/env bash
# Verifies that the toolchain versions Bazel uses agree with package.json.
#
# Usage:
#   toolchain_version_sync_test.sh pnpm <MODULE.bazel> <package.json>
#   toolchain_version_sync_test.sh nodejs <MODULE.bazel> <package.json> <.nvmrc>
set -euo pipefail

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

tool="$1"
bazel_file="$2"
package_json="$3"

case "${tool}" in
  pnpm)
    bazel_version="$(sed -nE 's/^pnpm\.pnpm\(.*pnpm_version = "([^"]+)".*/\1/p' "${bazel_file}")"
    package_version="$(sed -nE 's/.*"packageManager": *"pnpm@([^"+]+).*/\1/p' "${package_json}")"
    [[ -n "${bazel_version}" ]] || fail "no pnpm_version found in ${bazel_file}"
    [[ -n "${package_version}" ]] || fail "no pnpm packageManager found in ${package_json}"
    [[ "${bazel_version}" == "${package_version}" ]] ||
      fail "pnpm is ${bazel_version} in ${bazel_file}, but ${package_version} in ${package_json}"
    ;;
  nodejs)
    bazel_version="$(sed -nE 's/^ *node_version = "([^"]+)".*/\1/p' "${bazel_file}")"
    nvmrc_version="$(tr -d 'v[:space:]' <"$4")"
    # Only the caret form (^x.y.z) is supported: same major, and not lower.
    minimum="$(sed -nE 's/.*"node": *"\^([0-9]+\.[0-9]+\.[0-9]+)".*/\1/p' "${package_json}")"
    [[ "${bazel_version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] ||
      fail "${bazel_file} must set an exact x.y.z node_version, got '${bazel_version}'"
    [[ "${bazel_version}" == "${nvmrc_version}" ]] ||
      fail "Node.js is ${bazel_version} in ${bazel_file}, but ${nvmrc_version} in $4"
    [[ -n "${minimum}" ]] || fail "no engines.node range of the form ^x.y.z in ${package_json}"
    lowest="$(printf '%s\n%s\n' "${minimum}" "${bazel_version}" | sort -V | head -n 1)"
    [[ "${bazel_version%%.*}" == "${minimum%%.*}" && "${lowest}" == "${minimum}" ]] ||
      fail "Node.js ${bazel_version} in ${bazel_file} is outside ^${minimum} in ${package_json}"
    ;;
  *)
    fail "unknown tool '${tool}'"
    ;;
esac

echo "PASS: ${tool} ${bazel_version}"
