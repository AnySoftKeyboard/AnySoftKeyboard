"Define linter aspects"

load("@aspect_rules_lint//lint:buildifier.bzl", "lint_buildifier_aspect")
load("@aspect_rules_lint//lint:checkstyle.bzl", "lint_checkstyle_aspect")
load("@aspect_rules_lint//lint:lint_test.bzl", "lint_test")
load("//tools:oxlint.bzl", "lint_oxlint_aspect")

buildifier = lint_buildifier_aspect(
    binary = Label("@buildifier_prebuilt//:buildifier"),
)

buildifier_test = lint_test(aspect = buildifier)

oxlint = lint_oxlint_aspect(
    args = ["--deny-warnings"],
    binary = "@multitool//tools/oxlint",
    config = Label("//:.oxlintrc.json"),
)

oxlint_test = lint_test(aspect = oxlint)

checkstyle = lint_checkstyle_aspect(
    binary = Label("//tools:checkstyle"),
    config = Label("//config/checkstyle:checkstyle.xml"),
    data = [Label("//config/checkstyle:suppressions.xml")],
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
    """Wrap checkstyle_test over a filegroup of source files with CI phase tags.

    Args:
      name: Name of the generated checkstyle test target.
      srcs: Source files to lint with Checkstyle.
      size: Bazel test size (defaults to "small").
      tags: Optional list of Bazel tags (defaults to ["ci:premerge"]).
    """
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

def buildifier_package_test(name = "buildifier", srcs = None, tags = None):
    """Lint all Starlark files in the current package with Buildifier.

    Args:
      name: Name of the generated buildifier test target.
      srcs: Optional list of Starlark files to lint; defaults to BUILD/MODULE/*.bzl in the package.
      tags: Optional list of Bazel tags (defaults to ["ci:premerge"]).
    """
    if tags == None:
        tags = ["ci:premerge"]
    if srcs == None:
        srcs = native.glob(
            [
                "BUILD",
                "BUILD.bazel",
                "MODULE.bazel",
                "*.bzl",
            ],
            allow_empty = True,
        )

    srcs_target = "{}_srcs".format(name)
    native.filegroup(
        name = srcs_target,
        srcs = srcs,
        tags = ["starlark"],
    )

    buildifier_test(
        name = name,
        size = "small",
        srcs = [":" + srcs_target],
        tags = tags,
    )
