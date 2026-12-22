"""Bazel rule and macro for emitting JavaScript files from TypeScript sources using tsc."""

load("@aspect_rules_ts//ts:defs.bzl", "TsConfigInfo")
load("@bazel_lib//lib:copy_to_bin.bzl", "COPY_FILE_TO_BIN_TOOLCHAINS", "copy_files_to_bin_actions")

_JS_OUT_EXTS = {
    "cts": "cjs",
    "mts": "mjs",
}

def _tsc_emit_js_impl(ctx):
    srcs_inputs = copy_files_to_bin_actions(ctx, ctx.files.srcs)
    if not srcs_inputs:
        fail("No source files provided to tsc_emit_js rule.")

    outputs = ctx.outputs.outs
    tsconfig = ctx.file._tsconfig
    tsconfig_deps = ctx.attr._tsconfig[TsConfigInfo].deps if TsConfigInfo in ctx.attr._tsconfig else depset()
    tsconfig_path = tsconfig.path.removeprefix(ctx.bin_dir.path + "/")

    args = ctx.actions.args()
    args.add_all([
        "--project",
        tsconfig_path,
        "--rootDir",
        ctx.label.package or ".",
        "--noCheck",
        "--skipLibCheck",
        "--noResolve",
        "--declaration",
        "false",
        "--isolatedDeclarations",
        "false",
    ])

    ctx.actions.run(
        executable = ctx.executable._tsc,
        inputs = depset(srcs_inputs + [tsconfig], transitive = [tsconfig_deps]),
        outputs = outputs,
        arguments = [args],
        env = {"BAZEL_BINDIR": ctx.bin_dir.path},
        mnemonic = "TscEmitJs",
        progress_message = "Transpiling (js) {} using tsc".format(ctx.label.name),
        use_default_shell_env = True,
    )

    return [DefaultInfo(files = depset(outputs))]

_tsc_emit_js = rule(
    implementation = _tsc_emit_js_impl,
    attrs = {
        "outs": attr.output_list(
            mandatory = True,
            doc = "Predeclared JavaScript output files.",
        ),
        "srcs": attr.label_list(
            allow_files = [".ts", ".tsx", ".mts", ".cts"],
            mandatory = True,
            doc = "TypeScript source files to transpile to JavaScript.",
        ),
        "_tsc": attr.label(
            default = Label("@npm_typescript//:tsc"),
            executable = True,
            cfg = "exec",
        ),
        "_tsconfig": attr.label(
            default = Label("//:tsconfig"),
            allow_single_file = [".json"],
        ),
    },
    toolchains = COPY_FILE_TO_BIN_TOOLCHAINS,
    doc = "Emits JavaScript files from TypeScript sources using tsc without type-checking or declarations.",
)

def tsc_emit_js(name, srcs, **kwargs):
    """Macro wrapper around `_tsc_emit_js` that predeclares `.js` outputs.

    Predeclaring outputs lets targets in the same package reference generated files
    such as `entry_point = "index.js"` without colliding with source-file copies.

    Args:
        name: Name of the target to create.
        srcs: List of TypeScript source file labels.
        **kwargs: Additional rule attributes passed through to `_tsc_emit_js`.
    """
    outs = []
    for src in srcs:
        if src.endswith((".ts", ".tsx", ".mts", ".cts")) and not src.endswith((".d.ts", ".d.mts", ".d.cts")):
            base, _, ext = src.rpartition(".")
            out_ext = _JS_OUT_EXTS.get(ext, "js")
            outs.append("{}.{}".format(base, out_ext))

    _tsc_emit_js(
        name = name,
        srcs = srcs,
        outs = outs,
        **kwargs,
    )
