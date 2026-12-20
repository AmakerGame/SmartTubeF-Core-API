#!/usr/bin/env python3
"""Probe the private InnerTube API with the official Android client data.

The script sends one request and prints what the answer holds: the top-level
keys, the badges, the formats and the AI disclosure label ("Made with AI").
It uses only the standard library.

Usage:
    python tools/probe_api.py next dQw4w9WgXcQ
    python tools/probe_api.py player dQw4w9WgXcQ --json out.json
    python tools/probe_api.py browse FEwhat_to_watch
    python tools/probe_api.py search "cats"
"""

import argparse
import gzip
import json
import sys
import urllib.request

CLIENT = {
    "clientName": "ANDROID",
    "clientVersion": "21.49.128",
    "androidSdkVersion": 30,
    "osName": "Android",
    "osVersion": "11",
    "deviceMake": "samsung",
    "deviceModel": "SM-S908E",
    "userAgent": "com.google.android.youtube/21.49.128 (Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip",
    "hl": "en",
    "gl": "US",
    "utcOffsetMinutes": 0,
}

API_KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
BASE = "https://www.youtube.com/youtubei/v1/"

# The website client is the one that returns the description panel with the
# "Made with AI" header in the plain next answer.
WEB_CLIENT = {
    "clientName": "WEB",
    "clientVersion": "2.20261201.01.00",
    "hl": "en",
    "gl": "US",
    "userAgent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36",
}

DESCRIPTION_MASK = (
    "engagementPanels.engagementPanelSectionListRenderer.content."
    "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel"
)

# Help article that the "Made with AI" / "Altered or synthetic content" label links to.
AI_ARTICLE = "15447836"


def body(**extra):
    request = {"context": {"client": dict(CLIENT)}}
    request.update(extra)
    return request


def call(method, payload, web=False):
    data = json.dumps(payload).encode("utf-8")
    client = WEB_CLIENT if web else CLIENT
    headers = {
        "Content-Type": "application/json; charset=UTF-8",
        "User-Agent": client["userAgent"],
        "Accept-Encoding": "gzip",
    }
    if web:
        headers["X-Goog-FieldMask"] = DESCRIPTION_MASK
    else:
        headers["X-Youtube-Client-Name"] = "3"
        headers["X-Youtube-Client-Version"] = CLIENT["clientVersion"]
    request = urllib.request.Request(
        BASE + method + "?key=" + API_KEY,
        data=data,
        headers=headers,
    )
    with urllib.request.urlopen(request, timeout=30) as answer:
        raw = answer.read()
        if answer.headers.get("Content-Encoding") == "gzip":
            raw = gzip.decompress(raw)
        return json.loads(raw.decode("utf-8"))


def walk(node, path=""):
    """Yield (path, value) for every key in the answer."""
    if isinstance(node, dict):
        for key, value in node.items():
            child = path + "." + key if path else key
            yield child, value
            yield from walk(value, child)
    elif isinstance(node, list):
        for index, value in enumerate(node):
            child = "%s[%d]" % (path, index)
            yield child, value
            yield from walk(value, child)


def find(node, needle):
    hits = []
    for path, value in walk(node):
        if isinstance(value, str) and needle.lower() in value.lower():
            hits.append((path, value))
    return hits


def show_badges(answer):
    print("\nbadges:")
    count = 0
    for path, value in walk(answer):
        key = path.rsplit(".", 1)[-1].split("[")[0]
        if not isinstance(value, dict):
            continue
        if key == "badgeViewModel":
            # New Elements badge: the server sends the text and the style.
            label = value.get("badgeText", "")
            style = value.get("badgeStyle", "")
            icon = value.get("iconName", "")
        elif key.endswith("adgeRenderer"):
            label = value.get("label") or value.get("badgeText") or ""
            style = (value.get("style") or {}).get("styleType") or ""
            icon = (value.get("icon") or {}).get("iconType") or ""
        else:
            continue
        print("  %s  label=%r style=%r icon=%s" % (path, label, style, icon))
        count += 1
    if count == 0:
        print("  none")


def show_ai_badge(answer):
    """Print the Elements badge whose text is "AI" (the made-with-AI chip)."""
    print("\nAI badge:")
    found = False
    for path, value in walk(answer):
        if path.endswith(".badgeViewModel") and isinstance(value, dict):
            if value.get("badgeText", "").strip().upper() == "AI":
                found = True
                print("  %s" % path)
                print("  text=%r style=%r icon=%r label=%r" % (
                    value.get("badgeText"),
                    value.get("badgeStyle"),
                    value.get("iconName"),
                    ((value.get("rendererContext") or {}).get("accessibilityContext") or {}).get("label"),
                ))
    if not found:
        print("  not found")


def show_formats(answer):
    streaming = answer.get("streamingData") or {}
    formats = streaming.get("formats") or []
    adaptive = streaming.get("adaptiveFormats") or []
    print("\nstreamingData keys:", ", ".join(sorted(streaming.keys())) or "none")
    print("formats: %d, adaptiveFormats: %d" % (len(formats), len(adaptive)))
    direct = sum(1 for item in formats + adaptive if item.get("url"))
    print("formats with direct url: %d" % direct)
    print("serverAbrStreamingUrl:", bool(streaming.get("serverAbrStreamingUrl")))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("method", choices=["player", "next", "browse", "search", "get_transcript"])
    parser.add_argument("value", help="video id, browse id, query or transcript params")
    parser.add_argument("--json", help="write the full answer to this file")
    parser.add_argument("--web", action="store_true",
                        help="send the WEB client context (needed for the description panel)")
    args = parser.parse_args()

    if args.web:
        CLIENT.clear()
        CLIENT.update(WEB_CLIENT)

    if args.method == "player":
        payload = body(videoId=args.value, contentCheckOk=True, racyCheckOk=True)
    elif args.method == "next":
        payload = body(videoId=args.value)
    elif args.method == "browse":
        payload = body(browseId=args.value)
    elif args.method == "search":
        payload = body(query=args.value)
    else:
        payload = body(params=args.value)

    answer = call(args.method, payload, web=args.web)
    print("method:", args.method)
    print("top-level keys:", ", ".join(answer.keys()))

    show_formats(answer)
    show_badges(answer)
    show_ai_badge(answer)

    hits = find(answer, AI_ARTICLE)
    print("\nAI disclosure label (%s):" % AI_ARTICLE)
    if hits:
        for path, value in hits[:5]:
            print("  %s -> %r" % (path, value))
    else:
        print("  not found")

    for word in ("Made with AI", "Altered or synthetic"):
        found = find(answer, word)
        print('text "%s": %s' % (word, found[0] if found else "not found"))

    if args.json:
        with open(args.json, "w", encoding="utf-8") as handle:
            json.dump(answer, handle, ensure_ascii=False, indent=2)
        print("\nfull answer: " + args.json)
    return 0


if __name__ == "__main__":
    sys.exit(main())
