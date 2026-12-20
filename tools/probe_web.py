#!/usr/bin/env python3
"""Compare the AI label of a video on the web page and in InnerTube answers.

Checks:
  * the public watch page HTML (ytInitialData);
  * WEB next (plain and with the watch/description masks);
  * ANDROID next (plain and with the watch mask);
  * ANDROID_VR next (plain).

Run from fork/youtubeapiandroid:
    python tools/probe_web.py idiOwHh3pwM
"""

import json
import re
import subprocess
import sys

KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
WWW = "https://www.youtube.com/youtubei/v1/"
WEB_UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")
ANDROID_UA = ("com.google.android.youtube/21.49.128 "
              "(Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip")
WATCH_MASK = ("contents.singleColumnWatchNextResults.results.results.contents."
              "slimVideoMetadataSectionRenderer")
AI_MASK = ("engagementPanels.engagementPanelSectionListRenderer.content."
           "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel")

WEB_CLIENT = {"clientName": "WEB", "clientVersion": "2.20261201.01.00", "hl": "en", "gl": "US"}
ANDROID_CLIENT = {
    "clientName": "ANDROID", "clientVersion": "21.49.128", "androidSdkVersion": 30,
    "osName": "Android", "osVersion": "11", "deviceMake": "samsung", "deviceModel": "SM-S908E",
    "userAgent": ANDROID_UA, "hl": "en", "gl": "US", "utcOffsetMinutes": 0,
}
VR_CLIENT = {
    "clientName": "ANDROID_VR", "clientVersion": "1.62.27", "androidSdkVersion": 32,
    "osName": "Android", "osVersion": "12L", "deviceMake": "Oculus", "deviceModel": "Quest 3",
    "hl": "en", "gl": "US", "utcOffsetMinutes": 0,
}


def curl(url, body=None, headers=None, method=None):
    cmd = ["curl", "-sS", "-m", "60", "--compressed", url]
    if method:
        cmd += ["-X", method]
    for name, value in (headers or {}).items():
        cmd += ["-H", name + ": " + value]
    if body is not None:
        cmd += ["-H", "Content-Type: application/json; charset=UTF-8", "-d", json.dumps(body)]
    proc = subprocess.run(cmd, capture_output=True)
    return proc.stdout.decode("utf-8", "replace")


def post(endpoint, client, video_id, mask=None, web_headers=False):
    body = {
        "context": {"client": client},
        "videoId": video_id,
        "contentCheckOk": True,
        "racyCheckOk": True,
    }
    headers = {"User-Agent": WEB_UA, "Origin": "https://www.youtube.com"}
    if web_headers:
        headers.update({
            "X-Youtube-Client-Name": "1",
            "X-Youtube-Client-Version": client["clientVersion"],
        })
    if mask:
        headers["X-Goog-FieldMask"] = mask
    text = curl(WWW + endpoint + "?key=" + KEY + "&prettyPrint=false", body, headers)
    try:
        return json.loads(text)
    except Exception:
        return {"_raw": text[:500]}


def find_key(node, key, out):
    if isinstance(node, dict):
        for k, v in node.items():
            if k == key:
                out.append(v)
            find_key(v, key, out)
    elif isinstance(node, list):
        for item in node:
            find_key(item, key, out)


def badges(data):
    found = []
    for key in ("slimVideoMetadataSectionRenderer", "videoPrimaryInfoRenderer", "videoMetadataViewModel"):
        blocks = []
        find_key(data, key, blocks)
        for block in blocks:
            text = json.dumps(block, ensure_ascii=False)
            for pat in ("metadataBadgeRenderer", "videoBadgeViewModel", "badgeViewModel"):
                if pat in text:
                    pos = text.find(pat)
                    found.append(key + ": " + text[max(0, pos - 80):pos + 320])
    return found


def has_ai(data):
    text = json.dumps(data, ensure_ascii=False)
    return {
        "howThisWasMade": "howThisWasMadeSectionViewModel" in text,
        "madeWithAI": "Made with AI" in text,
        "label_AI": '"label": "AI"' in text or '"label":"AI"' in text,
        "accessibility_AI": "Content was made with AI" in text,
    }


def main():
    video_id = sys.argv[1] if len(sys.argv) > 1 else "idiOwHh3pwM"
    html = curl("https://www.youtube.com/watch?v=" + video_id + "&hl=en&gl=US",
                headers={"User-Agent": WEB_UA, "Accept-Language": "en-US,en;q=0.9"})
    m = re.search(r"var ytInitialData = (\{.*?\});</script>", html, re.S)
    print("WATCH HTML:", len(html), "bytes; ytInitialData:", bool(m))
    if m:
        page = json.loads(m.group(1))
        print("  markers:", has_ai(page))
        for item in badges(page)[:4]:
            print("  badge:", item[:300])
        blocks = []
        find_key(page, "howThisWasMadeSectionViewModel", blocks)
        if blocks:
            print("  howThisWasMade:", json.dumps(blocks[0], ensure_ascii=False)[:400])

    tests = [
        ("WEB next full", "next", WEB_CLIENT, None, True),
        ("WEB next watch mask", "next", WEB_CLIENT, WATCH_MASK, True),
        ("WEB next AI mask", "next", WEB_CLIENT, AI_MASK, True),
        ("ANDROID next full", "next", ANDROID_CLIENT, None, False),
        ("ANDROID next watch mask", "next", ANDROID_CLIENT, WATCH_MASK, False),
        ("ANDROID next AI mask", "next", ANDROID_CLIENT, AI_MASK, False),
        ("VR next full", "next", VR_CLIENT, None, False),
        ("VR next watch mask", "next", VR_CLIENT, WATCH_MASK, False),
    ]
    for name, endpoint, client, mask, web_headers in tests:
        data = post(endpoint, client, video_id, mask, web_headers)
        text = json.dumps(data, ensure_ascii=False)
        print("\n" + name + ": " + str(len(text)) + " chars", has_ai(data))
        for item in badges(data)[:3]:
            print("  badge:", item[:300])


if __name__ == "__main__":
    main()
