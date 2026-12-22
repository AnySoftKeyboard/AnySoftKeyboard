"""Rule that produces a launcher executable for running bun check."""

def _bun_check_impl(ctx):
    out = ctx.actions.declare_file(ctx.label.name + ".sh")
    ctx.actions.expand_template(
        template = ctx.file._template,
        output = out,
        substitutions = {
            "@@BUN_RLOCATION@@": ctx.expand_location(
                "$(rlocationpath {})".format(ctx.attr._bun.label),
                targets = [ctx.attr._bun],
            ),
        },
        is_executable = True,
    )

    runfiles = ctx.runfiles(
        files = [ctx.executable._bun],
    ).merge(
        ctx.attr._bun[DefaultInfo].default_runfiles,
    )

    return [
        DefaultInfo(
            executable = out,
            runfiles = runfiles,
        ),
    ]

bun_check = rule(
    implementation = _bun_check_impl,
    executable = True,
    attrs = {
        "_bun": attr.label(
            default = Label("@multitool//tools/bun"),
            executable = True,
            cfg = "exec",
        ),
        "_template": attr.label(
            default = Label("//js:bun_check.sh.tpl"),
            allow_single_file = True,
        ),
    },
    doc = "Launcher executable that runs bun check in BAZEL_BINDIR.",
)
