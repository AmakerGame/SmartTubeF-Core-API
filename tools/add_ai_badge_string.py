#!/usr/bin/env python3
"""Add the short AI badge string (api_ai_badge) to all SmartTubeF locales."""
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "..", "SmartTubeF", "common", "src", "main", "res")

SHORT = {
    "uk": "ШІ",
    "ru": "ИИ",
    "be": "ШІ",
}


def main():
    updated = 0
    for name in sorted(os.listdir(RES)):
        if not name.startswith("values"):
            continue
        path = os.path.join(RES, name, "strings.xml")
        if not os.path.exists(path):
            continue
        with open(path, encoding="utf-8", newline="") as f:
            content = f.read()
        if 'name="api_ai_badge"' in content:
            continue
        locale = name[len("values-"):] if name.startswith("values-") else ""
        value = SHORT.get(locale, "AI")
        newline = "\r\n" if "\r\n" in content else "\n"
        line = '    <string name="api_ai_badge">%s</string>%s' % (value, newline)
        content = re.sub(r"</resources>\s*$", line + "</resources>" + newline, content)
        with open(path, "w", encoding="utf-8", newline="") as f:
            f.write(content)
        updated += 1
    print("locales updated:", updated)
    return 0


if __name__ == "__main__":
    sys.exit(main())
