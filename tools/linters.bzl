"Define linter aspects"

load("@aspect_rules_lint//lint:checkstyle.bzl", "lint_checkstyle_aspect")
load("@aspect_rules_lint//lint:lint_test.bzl", "lint_test")
load("//tools:oxlint.bzl", "lint_oxlint_aspect")

oxlint = lint_oxlint_aspect(
    args = ["--deny-warnings"],
    binary = "@multitool//tools/oxlint",
    config = "@@//:.oxlintrc.json",
)

oxlint_test = lint_test(aspect = oxlint)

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
