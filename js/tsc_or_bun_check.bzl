"""Rule that dispatches tsc emit actions to tsc and --noEmit checks to bun check."""

def _rlocation_path(ctx, file):
    if file.short_path.startswith("../"):
        return file.short_path[3:]
    return "{}/{}".format(ctx.workspace_name, file.short_path)

def _tsc_or_bun_check_impl(ctx):
    out = ctx.actions.declare_file(ctx.label.name + ".sh")
    ctx.actions.expand_template(
        template = ctx.file._template,
        output = out,
        substitutions = {
            "@@BUN_RLOCATION@@": _rlocation_path(ctx, ctx.executable.bun),
            "@@TSC_RLOCATION@@": _rlocation_path(ctx, ctx.executable.tsc),
        },
        is_executable = True,
    )

    runfiles = ctx.runfiles(
        files = [ctx.executable.bun, ctx.executable.tsc],
    ).merge(
        ctx.attr.bun[DefaultInfo].default_runfiles,
    ).merge(
        ctx.attr.tsc[DefaultInfo].default_runfiles,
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
        "bun": attr.label(
            mandatory = True,
            executable = True,
            cfg = "exec",
        ),
        "tsc": attr.label(
            mandatory = True,
            executable = True,
            cfg = "exec",
        ),
        "_template": attr.label(
            default = "//js:tsc_or_bun_check.sh.tpl",
            allow_single_file = True,
        ),
    },
    doc = "Dispatches tsc emit actions to tsc and isolated --noEmit type-checking to bun check.",
)
