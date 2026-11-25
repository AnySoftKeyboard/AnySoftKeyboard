#!/usr/bin/env python3
"""Unit tests for scripts/ci/detect_affected_scope.py."""

import json
import tempfile
import unittest
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
import detect_affected_scope  # noqa: E402


REPO_ROOT = Path(__file__).resolve().parents[2]


class DetectAffectedScopeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.packs = [
            ":addons:languages:arabic",
            ":addons:languages:czech",
            ":addons:languages:french",
            ":addons:quicktexts:bbcodes",
            ":addons:themes:ics",
        ]
        self.shard_map = detect_affected_scope.compute_addon_shard_map(self.packs)

    def test_shard_map_matches_modules_sharder_algorithm(self) -> None:
        # Index 0 -> addons_0; Index 1 -> addons_2; Index 2 -> addons_1; Index 3 -> addons_0
        self.assertEqual(self.shard_map[":addons:languages:arabic"], "addons_0")
        self.assertEqual(self.shard_map[":addons:languages:czech"], "addons_2")
        self.assertEqual(self.shard_map[":addons:languages:french"], "addons_1")
        self.assertEqual(self.shard_map[":addons:quicktexts:bbcodes"], "addons_0")
        self.assertEqual(self.shard_map[":addons:themes:ics"], "addons_2")

    def test_empty_diff(self) -> None:
        result = detect_affected_scope.detect_scope([], "main", [], self.shard_map)
        self.assertEqual(result["run_bazel"], "true")
        self.assertEqual(result["run_android_static"], "false")
        self.assertEqual(result["run_lint_debug"], "false")
        self.assertEqual(result["is_release_branch"], "false")
        self.assertEqual(result["force_full"], "false")
        self.assertEqual(json.loads(str(result["test_shards"])), [])
        self.assertEqual(result["has_test_shards"], "false")

    def test_docs_and_js_only_changes_skip_gradle_tests(self) -> None:
        files = ["docs/CICD.md", "js/check_all_green/green_checker.ts", ".github/workflows/ci-merge-queue.yml"]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(result["run_bazel"], "true")
        self.assertEqual(result["run_android_static"], "false")
        self.assertEqual(result["run_lint_debug"], "false")
        self.assertEqual(json.loads(str(result["test_shards"])), [])
        self.assertEqual(result["has_test_shards"], "false")

    def test_scripts_ci_change_runs_static_only(self) -> None:
        files = ["scripts/ci/ci_check.sh"]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(result["run_android_static"], "true")
        self.assertEqual(result["run_lint_debug"], "false")
        self.assertEqual(json.loads(str(result["test_shards"])), [])

    def test_ime_app_only_runs_app_shard(self) -> None:
        files = ["ime/app/src/main/java/com/anysoftkeyboard/AnySoftKeyboard.java"]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(result["run_android_static"], "true")
        self.assertEqual(result["run_lint_debug"], "true")
        self.assertEqual(json.loads(str(result["test_shards"])), ["app"])
        self.assertEqual(result["has_test_shards"], "true")

    def test_api_or_non_app_ime_runs_non_app_and_app(self) -> None:
        for path in ("api/src/main/java/Foo.java", "ime/base/src/main/java/Bar.java"):
            with self.subTest(path=path):
                result = detect_affected_scope.detect_scope([path], "main", [], self.shard_map)
                self.assertEqual(result["run_android_static"], "true")
                self.assertEqual(result["run_lint_debug"], "true")
                self.assertEqual(json.loads(str(result["test_shards"])), ["non_app", "app"])

    def test_addons_base_runs_all_three_addon_shards(self) -> None:
        files = ["addons/base/src/main/java/Base.java"]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(result["run_android_static"], "true")
        self.assertEqual(result["run_lint_debug"], "true")
        self.assertEqual(json.loads(str(result["test_shards"])), ["addons_0", "addons_1", "addons_2"])

    def test_single_addon_pack_routes_to_exact_shard(self) -> None:
        files = ["addons/languages/french/pack/src/main/res/xml/keyboards.xml"]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(json.loads(str(result["test_shards"])), ["addons_1"])

    def test_multiple_packs_across_shards(self) -> None:
        files = [
            "addons/languages/arabic/pack/src/main/res/xml/keyboards.xml",
            "addons/themes/ics/apk/src/main/AndroidManifest.xml",
        ]
        result = detect_affected_scope.detect_scope(files, "main", [], self.shard_map)
        self.assertEqual(json.loads(str(result["test_shards"])), ["addons_0", "addons_2"])

    def test_root_build_files_trigger_all_five_shards(self) -> None:
        for path in (
            "build.gradle",
            "settings.gradle",
            "gradle.properties",
            "gradle/libs.versions.toml",
            "buildSrc/src/main/groovy/Plugin.groovy",
            "scripts/modules_sharder.py",
            ".github/workflows/ci-pr.yml",
        ):
            with self.subTest(path=path):
                result = detect_affected_scope.detect_scope([path], "main", [], self.shard_map)
                self.assertEqual(result["run_android_static"], "true")
                self.assertEqual(result["run_lint_debug"], "true")
                self.assertEqual(
                    json.loads(str(result["test_shards"])),
                    ["non_app", "app", "addons_0", "addons_1", "addons_2"],
                )

    def test_module_gradle_files_route_only_to_owning_shard(self) -> None:
        app_result = detect_affected_scope.detect_scope(["ime/app/build.gradle"], "main", [], self.shard_map)
        self.assertEqual(app_result["run_android_static"], "true")
        self.assertEqual(app_result["run_lint_debug"], "true")
        self.assertEqual(json.loads(str(app_result["test_shards"])), ["app"])

        pack_result = detect_affected_scope.detect_scope(
            ["addons/languages/french/pack/build.gradle"], "main", [], self.shard_map
        )
        self.assertEqual(json.loads(str(pack_result["test_shards"])), ["addons_1"])

    def test_discover_addon_packs_sorts_prefix_names_in_tree_order(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            (tmp / "settings.gradle").write_text(
                "include ':addons:languages:foo2:pack', ':addons:languages:foo2:apk'\n"
                "include ':addons:languages:foo:pack', ':addons:languages:foo:apk'\n",
                encoding="utf-8",
            )
            (tmp / "addons/languages/foo/apk/src").mkdir(parents=True)
            (tmp / "addons/languages/foo2/apk/src").mkdir(parents=True)
            packs = detect_affected_scope.discover_addon_packs_from_settings(tmp)
            self.assertEqual(packs, [":addons:languages:foo", ":addons:languages:foo2"])

    def test_ci_full_label_forces_all_shards(self) -> None:
        result = detect_affected_scope.detect_scope(["README.md"], "main", ["enhancement", "ci:full"], self.shard_map)
        self.assertEqual(result["is_release_branch"], "false")
        self.assertEqual(result["force_full"], "true")
        self.assertEqual(result["run_android_static"], "true")
        self.assertEqual(result["run_lint_debug"], "true")
        self.assertEqual(
            json.loads(str(result["test_shards"])),
            ["non_app", "app", "addons_0", "addons_1", "addons_2"],
        )

    def test_release_branch_base_ref_forces_full_suite(self) -> None:
        result = detect_affected_scope.detect_scope(["README.md"], "release-branch-ime-v1.13-r2", [], self.shard_map)
        self.assertEqual(result["is_release_branch"], "true")
        self.assertEqual(result["force_full"], "true")
        self.assertEqual(
            json.loads(str(result["test_shards"])),
            ["non_app", "app", "addons_0", "addons_1", "addons_2"],
        )

    def test_discover_addon_packs_from_repo_settings(self) -> None:
        packs = detect_affected_scope.discover_addon_packs_from_settings(REPO_ROOT)
        self.assertIn(":addons:languages:arabic", packs)
        self.assertIn(":addons:themes:ics", packs)
        self.assertIn(":addons:quicktexts:bbcodes", packs)
        self.assertNotIn(":addons:base", packs)
        self.assertNotIn(":addons:languages:english", packs)

    def test_cli_writes_github_output(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            tmp = Path(tmpdir)
            changed = tmp / "changed.txt"
            out = tmp / "github_output.txt"
            changed.write_text("ime/app/build.gradle\n", encoding="utf-8")
            rc = detect_affected_scope.main(
                [
                    "--changed-files-file",
                    str(changed),
                    "--root-dir",
                    str(REPO_ROOT),
                    "--base-ref",
                    "main",
                    "--labels",
                    "",
                    "--github-output",
                    str(out),
                ]
            )
            self.assertEqual(rc, 0)
            text = out.read_text(encoding="utf-8")
            self.assertIn("run_bazel=true\n", text)
            self.assertIn("run_android_static=true\n", text)
            self.assertIn("run_lint_debug=true\n", text)
            self.assertIn("has_test_shards=true\n", text)


if __name__ == "__main__":
    unittest.main()
