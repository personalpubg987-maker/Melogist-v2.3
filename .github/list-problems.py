"""Prints every error in Gradle's problems report as "file:line message"."""

import json
import re
import sys

page = open(sys.argv[1], encoding="utf-8").read()
data = re.search(r"//\s*begin-report-data\s*(.*?)\s*//\s*end-report-data", page, re.S)
if data is None:
    sys.exit(f"No report data in {len(page)} characters: {page[-600:]}")
report = json.loads(data.group(1))
if not report.get("diagnostics"):
    print("No diagnostics in the report:", json.dumps(report)[:1500])


def text(value):
    if isinstance(value, str):
        return value
    if isinstance(value, list):
        return " ".join(filter(None, map(text, value)))
    if isinstance(value, dict):
        return " ".join(filter(None, (text(value.get(key)) for key in ("text", "name", "displayName"))))
    return ""


for problem in report.get("diagnostics", []):
    if str(problem.get("severity", "")).upper() != "ERROR":
        continue
    where = [f"{place.get('path', '').split('/kotlin/')[-1]}:{place.get('line', '')}" for place in problem.get("locations", []) if "path" in place]
    what = [text(problem.get(key)) for key in ("contextualLabel", "problemDetails", "problem")]
    print(" ".join(where), " | ".join(filter(None, what))[:260].replace("\n", " "))
