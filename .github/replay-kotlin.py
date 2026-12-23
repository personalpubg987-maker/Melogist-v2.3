"""Reruns the Kotlin compilations found in a Gradle log with the plain compiler, which lists every error, not only the first."""

import glob
import os
import re
import shlex
import subprocess
import sys

log = open(sys.argv[1], encoding="utf-8", errors="replace").read()
lines = [line for line in log.splitlines() if "-classpath" in line or "-Xfragments" in line or "-Xplugin" in line]
if not lines:
    hints = [line[:200] for line in log.splitlines() if re.search(r"compiler arg|arguments", line, re.I)]
    sys.exit("No compiler arguments in the log: " + " | ".join(hints[:10]))


def jars(name):
    found = glob.glob(os.path.expanduser(f"~/.gradle/caches/modules-2/files-2.1/*/{name}/*/*/{name}-*.jar"))
    return [path for path in found if "-sources" not in path]


compiler = sorted(jars("kotlin-compiler-embeddable"))[-1]
version = re.search(r"embeddable-(.*)\.jar", compiler).group(1)
classpath = [compiler]
for name in ("kotlin-stdlib", "kotlin-script-runtime", "kotlin-reflect", "kotlin-daemon-embeddable", "kotlinx-coroutines-core-jvm", "annotations"):
    found = sorted(jars(name))
    classpath += [path for path in found if version in path][:1] or found[-1:]

# Gradle hands the sources to the compiler separately, so they are not among the arguments.
MODULES = {
    "shared": {
        "commonMain": ["shared/src/commonMain/kotlin"],
        "jvmSharedMain": ["shared/src/jvmSharedMain/kotlin"],
        "androidMain": ["shared/src/androidMain/kotlin"],
        None: ["shared/build/generated"],
    },
    "androidApp": {
        "main": [f"androidApp/src/{name}/kotlin" for name in ("main", "standard", "debug", "standardDebug")]
        + ["androidApp/build/generated"],
    },
}


def sources(roots):
    return sorted(path for root in roots for path in glob.glob(f"Melogist-source/{root}/**/*.kt", recursive=True))


seen = set()
for line in lines:
    arguments = line[re.search(r"(^|\s)-", line).end() - 1:]
    parsed = [a for a in shlex.split(arguments) if a != "-Werror"]
    print(len(parsed), "arguments:", " ".join(a if len(a) < 160 else a[:80] + "..." for a in parsed)[:3000])
    module = next((name for name in MODULES if re.search(rf"/{name}/build/", arguments)), None)
    if module is None or module in seen:
        continue
    seen.add(module)
    if not any(a.endswith(".kt") for a in parsed):
        fragments = MODULES[module]
        files = {name: sources(roots) for name, roots in fragments.items() if name}
        for path in sources(fragments.get(None, [])):
            owner = "androidMain" if "/androidMain" in path or "ForAndroidMain" in path else "commonMain"
            if "test" not in path.lower():
                files[owner].append(path)
        if module == "shared":
            parsed = [a for a in parsed if not a.startswith("-Xfragment")]
            parsed += ["-Xmulti-platform", "-Xexpect-actual-classes", "-Xfragments=" + ",".join(files)]
            parsed.append("-Xfragment-refines=androidMain:jvmSharedMain,jvmSharedMain:commonMain")
            parsed.append("-Xfragment-sources=" + ",".join(f"{name}:{path}" for name, paths in files.items() for path in paths))
        parsed += [path for paths in files.values() for path in paths]
    open("kotlin.args", "w", encoding="utf-8").write("\n".join('"' + a.replace("\\", "\\\\").replace('"', '\\"') + '"' for a in parsed))
    run = subprocess.run(
        ["java", "-Xmx9g", "-Xss8m", "-cp", ":".join(classpath), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "@kotlin.args", "-nowarn"],
        capture_output=True, text=True,
    )
    out = [entry for entry in (run.stdout + run.stderr).splitlines() if not entry.startswith("WARNING")]
    errors = [re.sub(r"^\S*/kotlin/", "", entry) for entry in out if "error:" in entry]
    print(f"{module}: exit {run.returncode}, {len(errors)} errors")
    print("\n".join(errors[:250]) if errors else "\n".join(out[:20]))
