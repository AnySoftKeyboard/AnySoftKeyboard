"Define linter aspects"

load("@aspect_rules_lint//lint:checkstyle.bzl", "lint_checkstyle_aspect")
load("@aspect_rules_lint//lint:eslint.bzl", "lint_eslint_aspect")
load("@aspect_rules_lint//lint:lint_test.bzl", "lint_test")

eslint = lint_eslint_aspect(
    binary = "@@//tools:eslint",
    configs = [
        "@@//:eslintrc",
        "@@//:tsconfig",
    ],
)

eslint_test = lint_test(aspect = eslint)

checkstyle = lint_checkstyle_aspect(
    binary = "@@//tools:checkstyle",
    config = "@@//config/checkstyle:checkstyle.xml",
    data = ["@@//config/checkstyle:suppressions.xml"],
    rule_kinds = ["filegroup", "java_binary", "java_library"],
)

checkstyle_test = lint_test(aspect = checkstyle)

CHECKSTYLE_SRC_PATTERNS = [
    "**/*.java",
    "**/*.xml",
    "**/*.gradle",
    "**/*.groovy",
    "**/*.md",
    "**/*.sh",
    "**/*.properties",
    "**/*.yml",
    "**/beta.txt",
    "**/production.txt",
]

def checkstyle_srcs_test(name, srcs, size = "small", tags = None):
    """Wrap checkstyle_test over a filegroup of source files with CI phase tags."""
    if tags == None:
        tags = ["ci:premerge"]

    srcs_target = "{}_srcs".format(name)
    native.filegroup(
        name = srcs_target,
        srcs = srcs,
    )

    checkstyle_test(
        name = name,
        size = size,
        srcs = [":" + srcs_target],
        tags = tags,
    )
