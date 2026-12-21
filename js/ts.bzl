"""Helpers for testing"""

load("@aspect_rules_ts//ts:defs.bzl", "ts_project")
load("@bazel_skylib//rules:build_test.bzl", "build_test")
load("//tools:linters.bzl", "oxlint_test")

def ts_library(name, srcs, deps, **kwargs):
    """
    A macro to create a ts_project target.

    Args:
        name: The name of the target to create.
        srcs: The set of sources.
        deps: The needed dependencies.
        **kwargs: To pass to ts_project.
    """
    raw_tags = list(kwargs.pop("tags", []))
    if "manual" in raw_tags:
        ci_tags = raw_tags
    else:
        ci_tags = list(raw_tags)
        for tag in ("ci:premerge", "ci:merge_queue"):
            if tag not in ci_tags:
                ci_tags.append(tag)

    # https://github.com/aspect-build/rules_ts/blob/main/docs/rules.md#ts_project
    ts_project(
        name = name,
        srcs = srcs,
        transpiler = "tsc",
        declaration = True,
        isolated_typecheck = True,
        tsc = "//js:tsc_or_bun_check",
        tsconfig = "//:tsconfig",
        deps = deps,
        tags = ci_tags,
        **kwargs
    )

    build_test(
        name = "{}_transpile_test".format(name),
        targets = [name],
        size = "small",
        tags = ci_tags,
    )

    oxlint_test(
        name = "{}_oxlint_test".format(name),
        srcs = [name],
        testonly = True,
        size = "small",
        tags = ["ci:premerge"],
    )
