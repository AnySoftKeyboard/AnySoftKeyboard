"""Helpers for testing"""

load("@aspect_rules_ts//ts:defs.bzl", "ts_project")
load("//tools:linters.bzl", "oxlint_test")
load(":oxc_emitter.bzl", "oxc_emit_dts")
load(":tsc_emit_js.bzl", "tsc_emit_js")

def ts_library(name, srcs, deps, tags = None, **kwargs):
    """
    A macro to create a ts_project target.

    Args:
        name: The name of the target to create.
        srcs: The set of sources.
        deps: The needed dependencies.
        tags: Optional list of Bazel tags for test filtering (defaults to ["ci:premerge", "ci:merge_queue"]).
        **kwargs: To pass to ts_project.
    """
    if tags == None:
        tags = ["ci:premerge", "ci:merge_queue"]

    # https://github.com/aspect-build/rules_ts/blob/main/docs/rules.md#ts_project
    ts_project(
        name = name,
        srcs = srcs,
        transpiler = tsc_emit_js,
        declaration = True,
        declaration_transpiler = oxc_emit_dts,
        isolated_typecheck = True,
        tsc = "//js:bun_check",
        tsconfig = "//:tsconfig",
        deps = deps,
        tags = tags,
        **kwargs,
    )

    oxlint_test(
        name = "{}_oxlint_test".format(name),
        srcs = [name],
        testonly = True,
        size = "small",
        tags = ["ci:premerge"],
    )
