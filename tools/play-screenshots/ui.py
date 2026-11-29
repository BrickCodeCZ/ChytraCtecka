"""Malý pomocník pro ovládání emulátoru přes uiautomator.

python3 ui.py tap <resource-id nebo text>   -> klepne na prvek
python3 ui.py has <resource-id nebo text>   -> exit 0, když prvek existuje
"""
import re
import subprocess
import sys
import time

PKG = "io.github.marciano.smartreader"


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True)
    return subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], capture_output=True, text=True, encoding="utf-8").stdout


def find(key, xml):
    for node in re.findall(r"<node [^>]*>", xml):
        rid = re.search(r'resource-id="([^"]*)"', node).group(1)
        text = re.search(r' text="([^"]*)"', node).group(1)
        desc = re.search(r'content-desc="([^"]*)"', node).group(1)
        if rid in (key, f"{PKG}:id/{key}") or text == key or desc == key:
            b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            x1, y1, x2, y2 = map(int, b.groups())
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def main():
    cmd, key = sys.argv[1], sys.argv[2]
    for _ in range(5):
        pos = find(key, dump())
        if pos:
            if cmd == "tap":
                subprocess.run(["adb", "shell", "input", "tap", str(pos[0]), str(pos[1])])
            print(f"{cmd} {key} -> {pos}")
            return 0
        time.sleep(1.5)
    print(f"{cmd} {key} -> NENALEZENO", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
