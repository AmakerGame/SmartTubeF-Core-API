#!/usr/bin/env python3
"""Apply professional API string translations to SmartTubeF locales.

Reads api_tr_part*.json files next to this script. Each file maps a locale
suffix (ru, de, pt-rBR, ...) to {string_name: text}. The script updates
existing <string name="..."> lines in
fork/SmartTubeF/common/src/main/res/values-<locale>/strings.xml
and checks that every %d placeholder is kept.
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "..", "SmartTubeF", "common", "src", "main", "res")
LINE_RE = re.compile(r'(<string name="([^"]+)">)(.*?)(</string>)', re.S)
PLACEHOLDER_RE = re.compile(r'%[0-9$]*[sd]')


def escape(text):
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    text = text.replace("'", "\\'").replace('"', '\\"')
    return text


def main():
    translations = {}
    for name in sorted(os.listdir(HERE)):
        if name.startswith("api_tr_part") and name.endswith(".json"):
            with open(os.path.join(HERE, name), encoding="utf-8") as f:
                translations.update(json.load(f))

    errors = []
    total = 0
    for locale, strings in sorted(translations.items()):
        path = os.path.join(RES, "values-" + locale, "strings.xml")
        if not os.path.exists(path):
            errors.append("missing locale folder: " + locale)
            continue
        with open(path, encoding="utf-8", newline="") as f:
            content = f.read()
        newline = "\r\n" if "\r\n" in content else "\n"

        def repl(m):
            name = m.group(2)
            if name not in strings:
                return m.group(0)
            old_raw = m.group(3)
            new_text = strings[name]
            old_ph = sorted(PLACEHOLDER_RE.findall(old_raw))
            new_ph = sorted(PLACEHOLDER_RE.findall(new_text))
            if old_ph != new_ph:
                errors.append("%s/%s placeholders %s != %s" % (locale, name, old_ph, new_ph))
                return m.group(0)
            return m.group(1) + escape(new_text) + m.group(4)

        updated = LINE_RE.sub(repl, content)
        missing = [k for k in strings if ('name="%s"' % k) not in updated]
        if missing:
            errors.append("%s missing keys: %s" % (locale, ", ".join(missing)))
        if updated != content:
            with open(path, "w", encoding="utf-8", newline="") as f:
                f.write(updated)
            total += 1

    print("locales updated:", total, "of", len(translations))
    if errors:
        print("ERRORS:")
        for e in errors:
            print(" ", e)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
