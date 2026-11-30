#!/usr/bin/env python3
"""Verify CI toolchain config files stay in sync with repository build definitions."""

import tomllib
import unittest
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]


class CiConfigSyncTest(unittest.TestCase):
    def test_java_version_file_exists_and_is_used(self) -> None:
        java_ver = (REPO_ROOT / ".java-version").read_text(encoding="utf-8").strip()
        self.assertTrue(java_ver)
        action_yml = (
            REPO_ROOT / ".github/actions/setup-android-gradle/action.yml"
        ).read_text(encoding="utf-8")
        self.assertIn("java-version-file: \".java-version\"", action_yml)

    def test_ndk_version_single_source_of_truth(self) -> None:
        with (REPO_ROOT / "gradle/libs.versions.toml").open("rb") as fh:
            versions = tomllib.load(fh)["versions"]
        ndk_ver = versions.get("ndk", "")
        self.assertRegex(ndk_ver, r"^\d+\.\d+\.\d+$")

        ext_gradle = (REPO_ROOT / "gradle/root_all_projects_ext.gradle").read_text(
            encoding="utf-8"
        )
        self.assertIn("libs.versions.ndk.get()", ext_gradle)

        action_yml = (
            REPO_ROOT / ".github/actions/setup-android-gradle/action.yml"
        ).read_text(encoding="utf-8")
        self.assertIn("gradle/libs.versions.toml", action_yml)


if __name__ == "__main__":
    unittest.main()
