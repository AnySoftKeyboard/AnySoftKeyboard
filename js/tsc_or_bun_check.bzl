"""Rule that dispatches tsc emit actions to tsc and --noEmit checks to bun check."""

def _tsc_or_bun_check_impl(ctx):
    out = ctx.actions.declare_file(ctx.label.name + ".sh")
    ctx.actions.expand_template(
        template = ctx.file._template,
        output = out,
        substitutions = {
            "@@BUN_RLOCATION@@": ctx.expand_location(
                "$(rlocationpath {})".format(ctx.attr._bun.label),
                targets = [ctx.attr._bun],
            ),
            "@@TSC_RLOCATION@@": ctx.expand_location(
                "$(rlocationpath {})".format(ctx.attr._tsc.label),
                targets = [ctx.attr._tsc],
            ),
        },
        is_executable = True,
    )

    runfiles = ctx.runfiles(
        files = [ctx.executable._bun, ctx.executable._tsc],
    ).merge(
        ctx.attr._bun[DefaultInfo].default_runfiles,
    ).merge(
        ctx.attr._tsc[DefaultInfo].default_runfiles,
    )

    return [
        DefaultInfo(
            executable = out,
            runfiles = runfiles,
        ),
    ]

tsc_or_bun_check = rule(
    implementation = _tsc_or_bun_check_impl,
    executable = True,
    attrs = {
        "_bun": attr.label(
            default = Label("@multitool//tools/bun"),
            executable = True,
            cfg = "exec",
        ),
        "_template": attr.label(
            default = "//js:tsc_or_bun_check.sh.tpl",
            allow_single_file = True,
        ),
        "_tsc": attr.label(
            default = Label("@npm_typescript//:tsc"),
            executable = True,
            cfg = "exec",
        ),
    },
    doc = "Dispatches tsc emit actions to tsc and isolated --noEmit type-checking to bun check.",
)
