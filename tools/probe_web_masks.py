#!/usr/bin/env python3
"""Find small WEB next field masks for title, channel, badges and the AI block.

Run from fork/youtubeapiandroid:
    python tools/probe_web_masks.py idiOwHh3pwM
"""

import json
import subprocess
import sys

KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
WWW = "https://www.youtube.com/youtubei/v1/next?key=" + KEY + "&prettyPrint=false"
WEB_UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")
CLIENT = {"clientName": "WEB", "clientVersion": "2.20261201.01.00", "hl": "en", "gl": "US"}

BASE = "contents.twoColumnWatchNextResults.results.results.contents"
MASKS = {
    "primary": BASE + ".videoPrimaryInfoRenderer",
    "primary_badges": BASE + ".videoPrimaryInfoRenderer.badges",
    "primary_title_badges": (BASE + ".videoPrimaryInfoRenderer.title,"
                             + BASE + ".videoPrimaryInfoRenderer.badges"),
    "primary_secondary_owner": (BASE + ".videoPrimaryInfoRenderer,"
                                + BASE + ".videoSecondaryInfoRenderer.owner"),
    "contents": BASE,
    "ai_panel": ("engagementPanels.engagementPanelSectionListRenderer.content."
                 "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel"),
    "primary_plus_ai": (BASE + ".videoPrimaryInfoRenderer,"
                        + "engagementPanels.engagementPanelSectionListRenderer.content."
                          "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel"),
    "info_lean": (BASE + ".videoPrimaryInfoRenderer,"
                  + BASE + ".videoSecondaryInfoRenderer.owner.videoOwnerRenderer.title,"
                  + BASE + ".videoSecondaryInfoRenderer.owner.videoOwnerRenderer.navigationEndpoint.browseEndpoint.browseId,"
                  + "engagementPanels.engagementPanelSectionListRenderer.content."
                    "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel"),
}


def post(mask, video_id):
    body = {"context": {"client": CLIENT}, "videoId": video_id, "contentCheckOk": True, "racyCheckOk": True}
    cmd = ["curl", "-sS", "-m", "60", "--compressed", "-X", "POST", WWW,
           "-H", "Content-Type: application/json; charset=UTF-8",
           "-H", "User-Agent: " + WEB_UA,
           "-H", "Origin: https://www.youtube.com",
           "-H", "X-Youtube-Client-Name: 1",
           "-H", "X-Youtube-Client-Version: " + CLIENT["clientVersion"],
           "-d", json.dumps(body)]
    if mask:
        cmd += ["-H", "X-Goog-FieldMask: " + mask]
    out = subprocess.run(cmd, capture_output=True).stdout.decode("utf-8", "replace")
    return out


def main():
    video_id = sys.argv[1] if len(sys.argv) > 1 else "idiOwHh3pwM"
    for name, mask in MASKS.items():
        raw = post(mask, video_id)
        try:
            data = json.loads(raw)
            text = json.dumps(data, ensure_ascii=False)
            keys = []
            if "videoPrimaryInfoRenderer" in data.get("contents", {}).get(
                    "twoColumnWatchNextResults", {}).get("results", {}).get("results", {}).get(
                    "contents", [{}])[0]:
                keys.append("videoPrimaryInfoRenderer")
            print("%-26s %7d bytes  AI=%s  badgeAI=%s  title=%s  keys=%s" % (
                name, len(raw), "howThisWasMade" in text, '"label": "AI"' in text or '"label":"AI"' in text,
                '"title"' in text, keys))
            if name in ("primary", "primary_badges", "primary_title_badges", "primary_plus_ai", "primary_secondary_owner"):
                print("   sample:", text[:260].replace("\n", " "))
        except Exception as exc:
            print(name, "ERROR", exc, raw[:200])


if __name__ == "__main__":
    main()
