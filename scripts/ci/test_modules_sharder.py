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


if __name__ == "__main__":
    unittest.main()
