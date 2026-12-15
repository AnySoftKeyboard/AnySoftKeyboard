#!/usr/bin/env python3
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))

import modules_sharder  # noqa: E402


class CollectGradleModulesTest(unittest.TestCase):
    def test_collects_module_names_with_hyphens_and_underscores(self):
        modules = [":junit-sharding", ":ime:base-rx", ":ime:addons:quick_text"]
        with tempfile.TemporaryDirectory() as root:
            for module in modules:
                os.makedirs(os.path.join(root, *module[1:].split(":"), "src"))
            projects_lst = os.path.join(root, "projects.lst")
            with open(projects_lst, "w") as output:
                for module in modules:
                    output.write(f"+--- Project '{module}'\n")

            self.assertEqual(
                modules,
                modules_sharder._collect_gradle_modules(root, projects_lst),
            )


class ModuleTypeDetectionTest(unittest.TestCase):
    def _create_module(self, root: str, module: str, build_content: str, kts: bool = False, with_test: bool = True) -> None:
        mod_dir = os.path.join(root, *module[1:].split(":"))
        os.makedirs(os.path.join(mod_dir, "src", "main"), exist_ok=True)
        if with_test:
            os.makedirs(os.path.join(mod_dir, "src", "test"), exist_ok=True)
        build_file = "build.gradle.kts" if kts else "build.gradle"
        with open(os.path.join(mod_dir, build_file), "w", encoding="utf-8") as f:
            f.write(build_content)

    def test_detects_plain_java_and_java_library_modules(self):
        with tempfile.TemporaryDirectory() as root:
            self._create_module(root, ":junit-sharding", "apply plugin: 'java'\n")
            self._create_module(root, ":ime:touchoffset", "apply plugin: 'java-library'\n")
            self._create_module(root, ":ime:kts-java", 'plugins {\n    id("java-library")\n}\n', kts=True)
            self._create_module(root, ":ime:base", "apply plugin: 'com.android.library'\n")
            self._create_module(
                root,
                ":addons:themes:ics:pack",
                'apply from: "$rootDir/addons/gradle/theme_pack_lib.gradle"\n',
            )
            self._create_module(
                root,
                ":ime:commented",
                "// apply plugin: 'java-library'\napply plugin: 'com.android.library'\n",
            )

            self.assertTrue(modules_sharder.is_java_only_module(root, ":junit-sharding"))
            self.assertTrue(modules_sharder.is_java_only_module(root, ":ime:touchoffset"))
            self.assertTrue(modules_sharder.is_java_only_module(root, ":ime:kts-java"))
            self.assertFalse(modules_sharder.is_java_only_module(root, ":ime:base"))
            self.assertFalse(modules_sharder.is_java_only_module(root, ":addons:themes:ics:pack"))
            self.assertFalse(modules_sharder.is_java_only_module(root, ":ime:commented"))

    def test_resolves_tasks_for_java_vs_android_modules(self):
        with tempfile.TemporaryDirectory() as root:
            self._create_module(root, ":ime:touchoffset", "apply plugin: 'java-library'\n")
            self._create_module(root, ":ime:base", "apply plugin: 'com.android.library'\n")

            self.assertEqual(
                ["test", "jacocoTestReport"],
                modules_sharder.resolve_module_tasks(
                    root, ":ime:touchoffset", ["testDebugUnitTest", "testDebugUnitTestCoverage"]
                ),
            )
            self.assertEqual(
                ["compileTestJava"],
                modules_sharder.resolve_module_tasks(
                    root, ":ime:touchoffset", ["compileDebugUnitTestJavaWithJavac"]
                ),
            )
            self.assertEqual(
                ["testDebugUnitTest", "testDebugUnitTestCoverage"],
                modules_sharder.resolve_module_tasks(
                    root, ":ime:base", ["testDebugUnitTest", "testDebugUnitTestCoverage"]
                ),
            )

    def test_non_app_sharding_mixes_android_and_plain_java_tasks(self):
        with tempfile.TemporaryDirectory() as root:
            self._create_module(root, ":junit-sharding", "apply plugin: 'java'\n")
            self._create_module(root, ":ime:touchoffset", "apply plugin: 'java-library'\n")
            self._create_module(root, ":ime:base", "apply plugin: 'com.android.library'\n")
            self._create_module(root, ":ime:app", "apply plugin: 'com.android.application'\n")
            self._create_module(
                root, ":ime:addons:keyboard_themes", "apply plugin: 'com.android.library'\n", with_test=False
            )

            projects_lst = os.path.join(root, "projects.lst")
            with open(projects_lst, "w", encoding="utf-8") as f:
                for mod in (
                    ":junit-sharding",
                    ":ime:touchoffset",
                    ":ime:base",
                    ":ime:app",
                    ":ime:addons:keyboard_themes",
                ):
                    f.write(f"+--- Project '{mod}'\n")

            gradle_args = modules_sharder.build_gradle_args(
                projects_lst,
                root,
                "non_app",
                ["testDebugUnitTest", "testDebugUnitTestCoverage"],
            )
            self.assertEqual(
                ":junit-sharding:test :junit-sharding:jacocoTestReport "
                ":ime:touchoffset:test :ime:touchoffset:jacocoTestReport "
                ":ime:base:testDebugUnitTest :ime:base:testDebugUnitTestCoverage ",
                gradle_args,
            )

    def test_collect_unit_test_compile_tasks_handles_java_android_and_no_test_modules(self):
        with tempfile.TemporaryDirectory() as root:
            self._create_module(root, ":ime:app", "apply plugin: 'com.android.application'\n")
            self._create_module(root, ":ime:touchoffset", "apply plugin: 'java-library'\n")
            self._create_module(
                root, ":ime:addons:keyboard_themes", "apply plugin: 'com.android.library'\n", with_test=False
            )
            self._create_module(root, ":addons:base:apk", "apply plugin: 'com.android.library'\n")
            os.makedirs(os.path.join(root, "ime", "app", "build", "src", "test"), exist_ok=True)

            self.assertEqual(
                [
                    ":ime:app:compileDebugUnitTestJavaWithJavac",
                    ":ime:touchoffset:compileTestJava",
                    ":addons:base:apk:compileDebugUnitTestJavaWithJavac",
                ],
                modules_sharder.collect_unit_test_compile_tasks(root),
            )


if __name__ == "__main__":
    unittest.main()
