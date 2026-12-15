"""API for declaring an oxlint lint aspect compatible with rules_lint's lint_test."""

_MNEMONIC = "AspectRulesLintOxlint"

def _filter_srcs(rule):
    if "lint-genfiles" in rule.attr.tags:
        return rule.files.srcs
    return [s for s in rule.files.srcs if s.is_source and s.owner.workspace_name == ""]

def _oxlint_aspect_impl(target, ctx):
    if "no-lint" in ctx.rule.attr.tags:
        return []
    if ctx.rule.kind not in ctx.attr._rule_kinds:
        return []

    files_to_lint = _filter_srcs(ctx.rule)
    out = ctx.actions.declare_file("{}.{}.out".format(target.label.name, _MNEMONIC))
    exit_code = ctx.actions.declare_file("{}.{}.out.exit_code".format(target.label.name, _MNEMONIC))

    if len(files_to_lint) == 0:
        ctx.actions.run_shell(
            inputs = [],
            outputs = [out, exit_code],
            command = "touch {} && echo 0 > {}".format(out.path, exit_code.path),
        )
    else:
        oxlint = ctx.executable._oxlint
        config = ctx.file._config
        args = ctx.actions.args()
        args.add_all(ctx.attr._args)
        args.add("-c", config.path)
        args.add_all(files_to_lint)

        ctx.actions.run_shell(
            inputs = files_to_lint + [config],
            outputs = [out, exit_code],
            tools = [oxlint],
            command = "{OXLINT} \"$@\" >{stdout} 2>&1; echo $? > {exit_code}".format(
                OXLINT = oxlint.path,
                stdout = out.path,
                exit_code = exit_code.path,
            ),
            arguments = [args],
            mnemonic = _MNEMONIC,
            progress_message = "Linting %{label} with oxlint",
        )

    return [OutputGroupInfo(
        rules_lint_human = depset([out, exit_code]),
        _validation = depset([out]),
    )]

def lint_oxlint_aspect(
        binary,
        config,
        rule_kinds = ["js_library", "ts_project", "ts_project_rule"],
        args = []):
    """Create a rules_lint-compatible oxlint aspect."""
    return aspect(
        implementation = _oxlint_aspect_impl,
        attrs = {
            "_oxlint": attr.label(
                default = binary,
                executable = True,
                cfg = "exec",
            ),
            "_config": attr.label(
                default = config,
                allow_single_file = True,
                mandatory = True,
            ),
            "_rule_kinds": attr.string_list(
                default = rule_kinds,
            ),
            "_args": attr.string_list(
                default = args,
            ),
        },
    )
