"""Taps the first of the given labels on screen, or else the button nearest the bottom right. Exit 1 when setup is over."""

import re
import subprocess
import sys

subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
xml = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], capture_output=True, text=True).stdout
spots = {}
buttons = []
for node in re.findall(r"<node [^>]*>", xml):
    left, top, right, bottom = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node).groups())
    if 'clickable="true"' in node and 'enabled="true"' in node:
        buttons.append(((top + bottom) // 2, (left + right) // 2))
    for key in ("text", "content-desc"):
        label = re.search(rf' {key}="([^"]*)"', node)
        if label and label.group(1):
            spots.setdefault(label.group(1).lower(), ((left + right) // 2, (top + bottom) // 2))
for wanted in sys.argv[1:]:
    if wanted.lower() in spots:
        x, y = spots[wanted.lower()]
        subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)])
        print("tapped", wanted)
        sys.exit(0)
print("on screen:", " | ".join(spots)[:200])
if not any(label.startswith("step ") for label in spots) or not buttons:
    sys.exit(1)
y, x = max(buttons)
subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)])
print("tapped the last button")
