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

for line in lines:
    arguments = line[re.search(r"(^|\s)-", line).end() - 1:]
    parsed = [a for a in shlex.split(arguments) if a != "-Werror"]
    open("kotlin.args", "w", encoding="utf-8").write("\n".join('"' + a.replace("\\", "\\\\").replace('"', '\\"') + '"' for a in parsed))
    run = subprocess.run(
        ["java", "-Xmx8g", "-Xss8m", "-cp", ":".join(classpath), "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler", "@kotlin.args", "-nowarn"],
        capture_output=True, text=True,
    )
    out = (run.stdout + run.stderr).splitlines()
    errors = [re.sub(r"^\S*/kotlin/", "", entry) for entry in out if "error:" in entry]
    print(f"{len(parsed)} arguments, exit {run.returncode}, {len(errors)} errors")
    print("\n".join(errors[:250]) if errors else "\n".join(out[:20]))
