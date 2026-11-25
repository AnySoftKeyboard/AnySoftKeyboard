#!/usr/bin/env python3
"""Determine affected CI scope and Gradle test shards from changed file paths."""

import argparse
import json
import os
import re
import sys
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Set

CANONICAL_SHARD_ORDER = ["non_app", "app", "addons_0", "addons_1", "addons_2"]
RELEASE_BRANCH_RE = re.compile(r"^release-branch-.*-v.*\..*-r.*$")
SETTINGS_INCLUDE_RE = re.compile(r"['\"](:[^'\"]+)['\"]")
PROJECTS_LIST_RE = re.compile(r"---\s+Project\s+'([\w:_]+?)'")
ADDON_PACK_PATH_RE = re.compile(r"^addons/(languages|themes|quicktexts)/([^/]+)/")

ROOT_BUILD_OR_CI_PREFIXES = (
    "gradle/",
    "buildSrc/",
)
ROOT_BUILD_OR_CI_EXACT = {
    "build.gradle",
    "settings.gradle",
    "gradle.properties",
    "scripts/modules_sharder.py",
    ".github/workflows/ci-pr.yml",
}
ANDROID_STATIC_PREFIXES = (
    "ime/",
    "api/",
    "addons/",
    "buildSrc/",
    "gradle/",
    "scripts/ci/",
)
ANDROID_STATIC_EXACT = {
    "settings.gradle",
}
LINT_DEBUG_PREFIXES = (
    "ime/",
    "api/",
    "addons/",
    "buildSrc/",
    "gradle/",
)


def _is_gradle_file(path: str) -> bool:
    basename = os.path.basename(path)
    return ".gradle" in basename


def _is_root_gradle_file(path: str) -> bool:
    return "/" not in path and (_is_gradle_file(path) or path == "gradle.properties")


def discover_addon_packs_from_settings(root_dir: Path) -> List[str]:
    """Discover addon pack module prefixes (e.g. ':addons:languages:arabic') in Gradle project order."""
    settings_path = root_dir / "settings.gradle"
    if not settings_path.is_file():
        return []

    modules: Set[str] = set()
    content = settings_path.read_text(encoding="utf-8")
    for line in content.splitlines():
        stripped = line.strip()
        if stripped.startswith("//") or not stripped.startswith("include"):
            continue
        for match in SETTINGS_INCLUDE_RE.findall(stripped):
            modules.add(match)

    packs: List[str] = []
    for module in modules:
        if (
            module.startswith(":addons:")
            and module.endswith(":apk")
            and ":base:" not in module
        ):
            src_dir = root_dir / module[1:].replace(":", "/") / "src"
            if src_dir.is_dir():
                packs.append(module[:-4])
    # Sort by path segments so Gradle tree order matches `./gradlew projects` even for prefix names.
    packs.sort(key=lambda pack: tuple(pack.split(":")))
    return packs


def discover_addon_packs_from_projects_list(
    root_dir: Path, projects_list_path: Path
) -> List[str]:
    """Discover addon pack module prefixes from a `./gradlew projects` output file."""
    modules: List[str] = []
    content = projects_list_path.read_text(encoding="utf-8")
    for line in content.splitlines():
        modules.extend(PROJECTS_LIST_RE.findall(line))

    packs: List[str] = []
    for module in modules:
        if (
            module.startswith(":addons:")
            and module.endswith(":apk")
            and ":base:" not in module
        ):
            src_dir = root_dir / module[1:].replace(":", "/") / "src"
            if src_dir.is_dir():
                packs.append(module[:-4])
    return packs


def compute_addon_shard_map(packs: Sequence[str]) -> Dict[str, str]:
    """Map each addon pack prefix (e.g. ':addons:languages:arabic') to its modulo-3 shard.

    Matches `scripts/modules_sharder.py` exactly:
      - `addons_0`: starts at shard_index=0 -> packs with (0 + i) % 3 == 0
      - `addons_1`: starts at shard_index=1 -> packs with (1 + i) % 3 == 0
      - `addons_2`: starts at shard_index=2 -> packs with (2 + i) % 3 == 0
    """
    shard_map: Dict[str, str] = {}
    for shard_name, start_index in (("addons_0", 0), ("addons_1", 1), ("addons_2", 2)):
        shard_index = start_index
        for pack in packs:
            if shard_index % 3 == 0:
                shard_map[pack] = shard_name
            shard_index += 1
    return shard_map


def detect_scope(
    changed_files: Sequence[str],
    base_ref: str,
    labels: Sequence[str],
    addon_shard_map: Dict[str, str],
) -> Dict[str, object]:
    """Compute affected CI scope outputs for the given changed files and PR metadata."""
    normalized_files = [f.strip().removeprefix("./") for f in changed_files if f.strip()]
    normalized_labels = {lbl.strip() for lbl in labels if lbl.strip()}

    is_release_branch = bool(RELEASE_BRANCH_RE.match(base_ref.strip()))
    force_full = is_release_branch or ("ci:full" in normalized_labels)

    run_android_static = False
    run_lint_debug = False
    selected_shards: Set[str] = set()

    if force_full:
        run_android_static = True
        run_lint_debug = True
        selected_shards.update(CANONICAL_SHARD_ORDER)
    else:
        for path in normalized_files:
            if path in ANDROID_STATIC_EXACT or path.startswith(ANDROID_STATIC_PREFIXES) or _is_gradle_file(path):
                run_android_static = True

            if path.startswith(LINT_DEBUG_PREFIXES) or _is_gradle_file(path):
                run_lint_debug = True

            if path in ROOT_BUILD_OR_CI_EXACT or path.startswith(ROOT_BUILD_OR_CI_PREFIXES) or _is_root_gradle_file(path):
                run_android_static = True
                run_lint_debug = True
                selected_shards.update(CANONICAL_SHARD_ORDER)
                continue

            if path.startswith("api/") or path.startswith("junit-sharding/"):
                selected_shards.add("non_app")
                if path.startswith("api/"):
                    selected_shards.add("app")
                else:
                    run_android_static = True
            elif path.startswith("ime/app/"):
                selected_shards.add("app")
            elif path.startswith("ime/"):
                selected_shards.add("non_app")
                selected_shards.add("app")
            elif path.startswith("addons/base/"):
                selected_shards.update(["addons_0", "addons_1", "addons_2"])
            elif path.startswith("addons/"):
                pack_match = ADDON_PACK_PATH_RE.match(path)
                if pack_match:
                    category, pack_name = pack_match.groups()
                    module_prefix = f":addons:{category}:{pack_name}"
                    if module_prefix in addon_shard_map:
                        selected_shards.add(addon_shard_map[module_prefix])
                    elif module_prefix == ":addons:languages:english":
                        # English pack is bundled directly into :ime:app (no separate :apk module).
                        selected_shards.add("app")
                    else:
                        selected_shards.update(["addons_0", "addons_1", "addons_2"])
                else:
                    selected_shards.update(["addons_0", "addons_1", "addons_2"])

    ordered_shards = [s for s in CANONICAL_SHARD_ORDER if s in selected_shards]

    return {
        "run_bazel": "true",
        "run_android_static": "true" if run_android_static else "false",
        "run_lint_debug": "true" if run_lint_debug else "false",
        "is_release_branch": "true" if is_release_branch else "false",
        "force_full": "true" if force_full else "false",
        "test_shards": json.dumps(ordered_shards),
        "has_test_shards": "true" if ordered_shards else "false",
    }


def write_outputs(outputs: Dict[str, object], github_output_path: Optional[Path]) -> None:
    """Write key=value outputs to GITHUB_OUTPUT or stdout."""
    lines = [f"{key}={value}" for key, value in outputs.items()]
    rendered = "\n".join(lines) + "\n"
    if github_output_path is not None:
        with github_output_path.open("a", encoding="utf-8") as fh:
            fh.write(rendered)
    else:
        sys.stdout.write(rendered)


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Detect affected CI scope from changed files.")
    parser.add_argument(
        "--changed-files-file",
        required=True,
        type=Path,
        help="Path to file containing newline-separated changed repo-relative paths.",
    )
    parser.add_argument(
        "--projects-list",
        type=Path,
        default=None,
        help="Optional path to `./gradlew projects | grep Project` output.",
    )
    parser.add_argument(
        "--root-dir",
        type=Path,
        default=Path(__file__).resolve().parents[2],
        help="Repository root directory.",
    )
    parser.add_argument(
        "--base-ref",
        default="main",
        help="PR base branch ref name.",
    )
    parser.add_argument(
        "--labels",
        default="",
        help="Comma-separated PR labels.",
    )
    parser.add_argument(
        "--github-output",
        type=Path,
        default=None,
        help="Path to GITHUB_OUTPUT file.",
    )
    return parser.parse_args(argv)


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    changed_files = args.changed_files_file.read_text(encoding="utf-8").splitlines()
    labels = [lbl.strip() for lbl in args.labels.split(",") if lbl.strip()]

    if args.projects_list is not None:
        packs = discover_addon_packs_from_projects_list(args.root_dir, args.projects_list)
    else:
        packs = discover_addon_packs_from_settings(args.root_dir)

    addon_shard_map = compute_addon_shard_map(packs)
    outputs = detect_scope(
        changed_files=changed_files,
        base_ref=args.base_ref,
        labels=labels,
        addon_shard_map=addon_shard_map,
    )
    write_outputs(outputs, args.github_output)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
