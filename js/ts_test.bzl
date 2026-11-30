"""Helpers for testing"""

load("@aspect_rules_js//js:defs.bzl", "js_test")
load(":ts.bzl", "ts_library")

def ts_test(name, entry_point, deps, data = [], size = "small", tags = None):
    """
    A macro to create a jest-based test.

    Args:
        name: The name of the test target to create.
        entry_point: The test entry-point file.
        deps: The needed dependencies, including the code-under-test.
        data: The data dependencies of the test.
        size: the declared size of the test.
        tags: optional list of Bazel tags for test filtering (defaults by size).
    """
    if tags == None:
        tags = ["ci:postmerge"] if size in ("large", "enormous") else ["ci:premerge"]
    test_data = []
    test_data.extend(deps)

    lib_entry_point_name = "{}_entry_point_lib".format(name)
    ts_library(
        name = lib_entry_point_name,
        srcs = [entry_point],
        testonly = True,
        deps = test_data,
    )

    node_options = [
        "--enable-source-maps",
        "--test-force-exit",
    ]

    # for when bazel coverage is used
    coverage_node_options = [
        "--experimental-test-coverage",
        "--test-reporter=spec",  # keep normal test output in addition to lcov
        "--test-reporter-destination=stdout",
        "--test-reporter=lcov",
        "--test-reporter-destination=$$COVERAGE_OUTPUT_FILE",
        "--test-coverage-exclude=**/*.test.*",
    ]

    js_test(
        name = name,
        entry_point = lib_entry_point_name,
        data = [lib_entry_point_name] + test_data + data,
        args = [
            # args passed to process.argv
        ],
        node_options = select({
            "//tools:collect_code_coverage": node_options + coverage_node_options,
            "//conditions:default": node_options,
        }),
        env = {
            "NODE_PATH": "$(BINDIR):.",
            "FORCE_COLOR": "1",
        },
        size = size,
        tags = tags,
    )
