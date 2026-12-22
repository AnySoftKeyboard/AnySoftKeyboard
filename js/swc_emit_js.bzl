"""Bazel rule for emitting JavaScript files from TypeScript sources using swc."""

_JS_OUT_EXTS = {
    "cts": "cjs",
    "mts": "mjs",
}

def _swc_emit_js_impl(ctx):
    swc_tool = ctx.toolchains["@multitool//tools/swc:toolchain_type"].executable
    swcrc = ctx.file._swcrc
    outputs = []

    for src_file in ctx.files.srcs:
        out_ext = _JS_OUT_EXTS.get(src_file.extension, "js")
        out_name = "{}{}".format(src_file.basename[:-len(src_file.extension)], out_ext)
        out_file = ctx.actions.declare_file(out_name, sibling = src_file)
        outputs.append(out_file)

        args = ctx.actions.args()
        args.add_all([
            "compile",
            "--config-file",
            swcrc.path,
            "--source-maps",
            "inline",
            "--source-file-name",
            src_file.basename,
            "--out-file",
            out_file.path,
            src_file.path,
        ])

        ctx.actions.run(
            executable = swc_tool,
            inputs = [src_file, swcrc],
            outputs = [out_file],
            arguments = [args],
            mnemonic = "SwcEmitJs",
            progress_message = "Transpiling (js) {} using swc".format(src_file.short_path),
        )

    return [DefaultInfo(files = depset(outputs))]

swc_emit_js = rule(
    implementation = _swc_emit_js_impl,
    attrs = {
        "srcs": attr.label_list(
            allow_empty = False,
            allow_files = [".ts", ".tsx", ".mts", ".cts"],
            mandatory = True,
            doc = "TypeScript source files to transpile to JavaScript.",
        ),
        "_swcrc": attr.label(
            default = Label("//:.swcrc"),
            allow_single_file = True,
        ),
    },
    toolchains = ["@multitool//tools/swc:toolchain_type"],
    doc = "Emits JavaScript files from TypeScript sources using swc.",
)
