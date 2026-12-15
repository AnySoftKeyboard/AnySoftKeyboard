#!/bin/python3

import os
import re
import sys
from typing import Dict, List

_JAVA_PLUGIN_RE = re.compile(
    r"""(?:apply\s*\(\s*plugin\s*=|apply\s+plugin\s*:|\bid\s*\(?)\s*['"](?:java-library|java)['"]"""
)

_JAVA_TASK_ALIASES: Dict[str, str] = {
    "testDebugUnitTest": "test",
    "testDebugUnitTestCoverage": "jacocoTestReport",
    "compileDebugUnitTestJavaWithJavac": "compileTestJava",
}


def _module_dir(root_folder: str, module: str) -> str:
    rel_path = module[1:].replace(":", "/")
    return os.path.join(root_folder, rel_path) if rel_path else root_folder


def is_java_only_module(root_folder: str, module: str) -> bool:
    """Return True if the module's Gradle build script applies the plain java or java-library plugin."""
    mod_dir = _module_dir(root_folder, module)
    for build_name in ("build.gradle", "build.gradle.kts"):
        build_file = os.path.join(mod_dir, build_name)
        if os.path.isfile(build_file):
            with open(build_file, "r", encoding="utf-8") as f:
                lines = [re.sub(r"//.*", "", line) for line in f]
            return bool(_JAVA_PLUGIN_RE.search("\n".join(lines)))
    return False


def resolve_module_tasks(root_folder: str, module: str, requested_tasks: List[str]) -> List[str]:
    """Translate requested Android-style CI task names for plain Java modules."""
    if not is_java_only_module(root_folder, module):
        return list(requested_tasks)
    return [_JAVA_TASK_ALIASES.get(task, task) for task in requested_tasks]


def collect_unit_test_compile_tasks(root_folder: str) -> List[str]:
    """Collect module-qualified unit-test compile tasks for modules under ime, api, and addons."""
    tasks: List[str] = []
    for top_dir in ("ime", "api", "addons"):
        base = os.path.join(root_folder, top_dir)
        if not os.path.isdir(base):
            continue
        test_dirs: List[str] = []
        for dirpath, dirnames, _ in os.walk(base):
            dirnames[:] = sorted(d for d in dirnames if d != "build")
            if os.path.basename(dirpath) == "test" and os.path.basename(os.path.dirname(dirpath)) == "src":
                test_dirs.append(dirpath)
        for test_dir in sorted(test_dirs):
            mod_dir = os.path.dirname(os.path.dirname(test_dir))
            if not (
                os.path.isfile(os.path.join(mod_dir, "build.gradle"))
                or os.path.isfile(os.path.join(mod_dir, "build.gradle.kts"))
            ):
                continue
            rel = os.path.relpath(mod_dir, root_folder).replace(os.sep, "/")
            module = f":{rel.replace('/', ':')}"
            for resolved_task in resolve_module_tasks(
                root_folder, module, ["compileDebugUnitTestJavaWithJavac"]
            ):
                tasks.append(f"{module}:{resolved_task}")
    return tasks


def _collect_gradle_modules(root_folder: str, projects_lst: str) -> List[str]:
    modules = list()
    with open(projects_lst, "r+") as settings_f:
        for line in settings_f.readlines():
            module_groups = re.findall(r"---\s+Project\s+\'([\w:-]+?)\'", line)
            modules.extend(module_groups)
    # Removing modules that do not have source files (thinking deployment, ime, pack, etc)
    def _has_src_file(module: str) -> bool:
        nonlocal root_folder
        src_folder = os.path.join(root_folder, module[1:].replace(":", "/"), "src")
        return os.path.isdir(src_folder)

    modules_with_src = filter(_has_src_file, modules)
    return list(modules_with_src)


def build_gradle_args(
    projects_lst: str,
    root_dir: str,
    sharding_type: str,
    tasks: List[str],
    modules_to_skip: List[str] = None,
) -> str:
    if modules_to_skip is None:
        modules_to_skip = list()

    print(f"modules from {root_dir} for sharding {sharding_type}:")
    all_modules = _collect_gradle_modules(root_dir, projects_lst)
    for module in all_modules:
        print(f" - {module}")
    for skip in modules_to_skip:
        if skip in all_modules:
            print(f" - remove {skip}")
            all_modules.remove(skip)

    extra_args = ""
    if sharding_type in ['addons_0', 'addons_1', 'addons_2']:
        packs = map(lambda apk: apk[:-4],
                    filter(lambda m: m.startswith(":addons:") and m.endswith(":apk") and not ":base:" in m, all_modules))
        shard_index = 0
        if sharding_type.endswith('_1'):
            shard_index = 1
        elif sharding_type.endswith('_2'):
            shard_index = 2
        modules_to_shard = list()
        # group 0 includes the base
        if shard_index == 0:
            modules_to_shard.extend([':addons:base', ':addons:base:apk'])

        for pack in packs:
            if shard_index % 3 == 0:
                modules_to_shard.extend([f"{pack}:pack", f"{pack}:apk"])
            shard_index += 1

    elif sharding_type == 'app':
        modules_to_shard = [":ime:app"]
        extra_args = "-PexcludeTestClasses=**/*AllSdkTest*"
    elif sharding_type == 'app_all_sdks':
        modules_to_shard = [":ime:app"]
        extra_args = "--tests=*AllSdkTest*"
    elif sharding_type == 'non_app':
        def _has_test_src(m: str) -> bool:
            return os.path.isdir(os.path.join(root_dir, m[1:].replace(":", "/"), "src", "test"))

        modules_to_shard = filter(lambda m: m != ":ime:app" and not m.startswith(":addons:") and _has_test_src(m), all_modules)
    elif sharding_type in ['binaries_0', 'binaries_1', 'binaries_2', 'binaries_app']:
        if sharding_type == 'binaries_app':
            modules_to_shard = [":ime:app"]
        else:
            packs = filter(lambda m: m.startswith(":addons:") and m.endswith(":apk") and not ":base:" in m, all_modules)
            shard_index = 0
            if sharding_type.endswith('_1'):
                shard_index = 1
            elif sharding_type.endswith('_2'):
                shard_index = 2
            modules_to_shard = list()
            for pack in packs:
                if shard_index % 3 == 0:
                    modules_to_shard.append(pack)
                shard_index += 1
    else:
        raise Exception(f"Unkown sharding_type '{sharding_type}'")

    tasks_to_run = list()
    for module in modules_to_shard:
        resolved_tasks = resolve_module_tasks(root_dir, module, tasks)
        tasks_to_run.extend([f"{module}:{task}" for task in resolved_tasks])

    gradle_cmd = ' '.join(tasks_to_run)
    return f"{gradle_cmd} {extra_args}"


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--unit-test-compile-tasks":
        for task in collect_unit_test_compile_tasks(sys.argv[2]):
            print(task)
        sys.exit(0)

    projects_lst = sys.argv[1]
    root_dir = sys.argv[2]
    sharding_type = sys.argv[3]
    tasks = sys.argv[4].split(",")
    output_file = sys.argv[5]
    modules_to_skip = list() if len(sys.argv) < 7 else sys.argv[6].split(",")

    gradle_args = build_gradle_args(projects_lst, root_dir, sharding_type, tasks, modules_to_skip)
    print(f"gradle args: {gradle_args}")

    with open(output_file, "w+") as output_f:
        output_f.write(gradle_args)
