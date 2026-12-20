#!/usr/bin/env python3
"""Live check of the SmartTubeF Core API through curl.

Covers the findings and bug fixes of the 21.49 API core:
  * ANDROID player works, returns SABR only and a visitorData token;
  * the format version header is accepted by the server;
  * the second host youtubei.googleapis.com answers the same request;
  * next with X-Goog-FieldMask is small and holds the AI badge (ubI47E4roVs);
  * fallback clients IOS and ANDROID_VR return direct adaptive URLs;
  * WEB next with a mask returns the "Made with AI" block;
  * WEB watch page and WEB next return the AI badge for idiOwHh3pwM
    (metadataBadgeRenderer with accessibility "AI: Content was made with AI");
  * transcript comes from the caption track baseUrl;
  * search, comments (two pages), resolve_url, updated_metadata work;
  * get_transcript returns HTTP 400 with a readable server message.

Run from fork/youtubeapiandroid:
    python tools/verify_core_api.py
"""

import json
import subprocess
import sys

KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
WWW = "https://www.youtube.com/youtubei/v1/"
GOOG = "https://youtubei.googleapis.com/youtubei/v1/"
VIDEO = "dQw4w9WgXcQ"
AI_VIDEO = "ubI47E4roVs"
WEB_AI_VIDEO = "idiOwHh3pwM"

ANDROID_UA = ("com.google.android.youtube/21.49.128 "
              "(Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip")
WEB_UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
          "(KHTML, like Gecko) Chrome/131.0 Safari/537.36")

ANDROID_CLIENT = {
    "clientName": "ANDROID", "clientVersion": "21.49.128", "androidSdkVersion": 30,
    "osName": "Android", "osVersion": "11", "deviceMake": "samsung", "deviceModel": "SM-S908E",
    "userAgent": ANDROID_UA, "hl": "en", "gl": "US", "utcOffsetMinutes": 0,
}
IOS_CLIENT = {
    "clientName": "IOS", "clientVersion": "20.47.4", "deviceMake": "Apple",
    "deviceModel": "iPhone16,2", "osName": "iPhone", "osVersion": "18.1.0.22B83",
    "hl": "en", "gl": "US", "utcOffsetMinutes": 0,
}
VR_CLIENT = {
    "clientName": "ANDROID_VR", "clientVersion": "1.62.27", "androidSdkVersion": 32,
    "osName": "Android", "osVersion": "12L", "deviceMake": "Oculus", "deviceModel": "Quest 3",
    "hl": "en", "gl": "US", "utcOffsetMinutes": 0,
}
WEB_CLIENT = {"clientName": "WEB", "clientVersion": "2.20261201.01.00", "hl": "en", "gl": "US"}

ANDROID_HEADERS = {
    "User-Agent": ANDROID_UA,
    "X-Youtube-Client-Name": "3",
    "X-Youtube-Client-Version": "21.49.128",
    "X-Goog-Api-Format-Version": "2",
}

WATCH_MASK = ("contents.singleColumnWatchNextResults.results.results.contents."
              "slimVideoMetadataSectionRenderer")
AI_MASK = ("engagementPanels.engagementPanelSectionListRenderer.content."
           "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel")
WEB_INFO_MASK = ("contents.twoColumnWatchNextResults.results.results.contents."
                 "videoPrimaryInfoRenderer,"
                 "contents.twoColumnWatchNextResults.results.results.contents."
                 "videoSecondaryInfoRenderer.owner.videoOwnerRenderer.title,"
                 "contents.twoColumnWatchNextResults.results.results.contents."
                 "videoSecondaryInfoRenderer.owner.videoOwnerRenderer."
                 "navigationEndpoint.browseEndpoint.browseId," + AI_MASK)
COMMENT_MASK = ("engagementPanels.engagementPanelSectionListRenderer.panelIdentifier,"
                "engagementPanels.engagementPanelSectionListRenderer.content."
                "sectionListRenderer.continuations")


def curl(method, url, body=None, headers=None):
    cmd = ["curl", "-sS", "-m", "60", "--compressed", "-X", method, url, "-w", "\n%{http_code}"]
    for name, value in (headers or {}).items():
        cmd += ["-H", name + ": " + value]
    if body is not None:
        cmd += ["-H", "Content-Type: application/json; charset=UTF-8", "-d", json.dumps(body)]
    proc = subprocess.run(cmd, capture_output=True)
    text = proc.stdout.decode("utf-8", "replace")
    head, _, code_text = text.rpartition("\n")
    try:
        code = int(code_text.strip().splitlines()[-1])
    except (ValueError, IndexError):
        code = 0
    return code, head, proc.stderr.decode("utf-8", "replace")


def post(host, method, client, extra=None, headers=None, context_extra=None):
    context = {"client": client, "user": {"enableSafetyMode": False, "lockedSafetyMode": False}}
    if context_extra:
        context.update(context_extra)
    payload = {"context": context}
    if extra:
        payload.update(extra)
    return curl("POST", host + method + "?key=" + KEY, payload, headers)


def parse(text):
    try:
        return json.loads(text)
    except Exception:
        return None


def walk(node):
    if isinstance(node, dict):
        for key, value in node.items():
            yield key, value
            yield from walk(value)
    elif isinstance(node, list):
        for value in node:
            yield from walk(value)


def player_body(video_id):
    return {
        "videoId": video_id, "contentCheckOk": True, "racyCheckOk": True,
        "playbackContext": {"contentPlaybackContext": {"html5Preference": "HTML5_PREF_WANTS"}},
    }


def find_ai_badge(answer):
    for key, value in walk(answer):
        if key == "badgeViewModel" and isinstance(value, dict):
            if str(value.get("badgeText", "")).strip().upper() == "AI":
                return value
    return None


def direct_counts(answer):
    streaming = (answer or {}).get("streamingData") or {}
    adaptive = streaming.get("adaptiveFormats") or []
    return len(adaptive), sum(1 for item in adaptive if item.get("url"))


def main():
    results = []

    def check(name, ok, detail):
        results.append(ok)
        print("%s  %s — %s" % ("PASS" if ok else "FAIL", name, detail))

    # 1. ANDROID player + visitorData
    code, body, err = post(WWW, "player", ANDROID_CLIENT, player_body(VIDEO), ANDROID_HEADERS)
    answer = parse(body)
    streaming = (answer or {}).get("streamingData") or {}
    status = ((answer or {}).get("playabilityStatus") or {}).get("status")
    adaptive_count, adaptive_direct = direct_counts(answer)
    visitor = ((answer or {}).get("responseContext") or {}).get("visitorData") or ""
    check("ANDROID player (format header sent)",
          code == 200 and status == "OK" and bool(streaming.get("serverAbrStreamingUrl")),
          "HTTP %s, status=%s, SABR=%s" % (code, status, bool(streaming.get("serverAbrStreamingUrl"))))
    check("ANDROID formats are SABR only",
          adaptive_count > 0 and adaptive_direct == 0,
          "adaptive=%d, direct=%d" % (adaptive_count, adaptive_direct))
    check("visitorData captured from responseContext",
          len(visitor) > 20, "len=%d" % len(visitor))

    # 2. Host fallback
    code, body, err = post(GOOG, "player", ANDROID_CLIENT, player_body(VIDEO), ANDROID_HEADERS)
    answer2 = parse(body)
    status2 = ((answer2 or {}).get("playabilityStatus") or {}).get("status")
    check("second host youtubei.googleapis.com", code == 200 and status2 == "OK",
          "HTTP %s, status=%s" % (code, status2))

    # 3. Field mask next + AI badge
    mask_headers = dict(ANDROID_HEADERS)
    mask_headers["X-Goog-FieldMask"] = WATCH_MASK
    code, body, err = post(WWW, "next", ANDROID_CLIENT, {"videoId": AI_VIDEO}, mask_headers)
    answer = parse(body)
    badge = find_ai_badge(answer)
    size_kb = len(body.encode("utf-8")) / 1024.0
    check("next field mask is small", code == 200 and 0 < size_kb < 500,
          "HTTP %s, %.1f KB (plain next is ~1.7 MB)" % (code, size_kb))
    check("AI badge in masked next", badge is not None,
          "text=%r style=%r" % (badge.get("badgeText"), badge.get("badgeStyle")) if badge else "not found")

    # 4. Fallback clients with direct URLs
    for name, client, user_agent in (
            ("IOS", IOS_CLIENT, "com.google.ios.youtube/20.47.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"),
            ("ANDROID_VR", VR_CLIENT,
             "com.google.android.apps.youtube.vr.oculus/1.62.27 "
             "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip")):
        code, body, err = post(WWW, "player", client, player_body(VIDEO), {"User-Agent": user_agent})
        answer = parse(body)
        count, direct = direct_counts(answer)
        ok_status = ((answer or {}).get("playabilityStatus") or {}).get("status") == "OK"
        check("%s direct adaptive URLs" % name, code == 200 and ok_status and count > 0 and direct == count,
              "HTTP %s, adaptive=%d, direct=%d" % (code, count, direct))

    # 5. WEB "Made with AI" panel
    web_headers = {"User-Agent": WEB_UA, "X-Goog-FieldMask": AI_MASK}
    code, body, err = post(WWW, "next", WEB_CLIENT, {"videoId": AI_VIDEO}, web_headers)
    answer = parse(body)
    has_block = False
    for key, value in walk(answer):
        if key == "howThisWasMadeSectionViewModel" and isinstance(value, dict):
            has_block = True
            break
    check("WEB description panel (Made with AI)",
          code == 200 and has_block and "15447836" in body,
          "HTTP %s, block=%s, link=%s, size=%d B" % (code, has_block, "15447836" in body, len(body)))

    # 5b. WEB watch page + WEB next for idiOwHh3pwM (AI badge on the web)
    code, html, err = curl("GET", "https://www.youtube.com/watch?v=" + WEB_AI_VIDEO + "&hl=en&gl=US",
                           headers={"User-Agent": WEB_UA, "Accept-Language": "en-US,en;q=0.9"})
    check("WEB watch page has AI badge and AI section",
          code == 200 and "howThisWasMadeSectionViewModel" in html
          and "Content was made with AI" in html,
          "HTTP %s, size=%d B, badge=%s, block=%s" % (
              code, len(html), "Content was made with AI" in html,
              "howThisWasMadeSectionViewModel" in html))

    web_headers = {
        "User-Agent": WEB_UA,
        "X-Youtube-Client-Name": "1",
        "X-Youtube-Client-Version": WEB_CLIENT["clientVersion"],
        "X-Goog-FieldMask": WEB_INFO_MASK,
    }
    code, body, err = post(WWW, "next", WEB_CLIENT, {"videoId": WEB_AI_VIDEO}, web_headers)
    answer = parse(body)
    web_badge = None
    web_block = False
    for key, value in walk(answer):
        if key == "metadataBadgeRenderer" and isinstance(value, dict):
            if str(value.get("label", "")).strip().upper() == "AI":
                web_badge = value
        if key == "howThisWasMadeSectionViewModel" and isinstance(value, dict):
            web_block = True
    badge_a11y = ((web_badge or {}).get("accessibilityData") or {}).get("label") or ""
    check("WEB AI badge in masked next (metadataBadgeRenderer)",
          code == 200 and web_badge is not None and "made with ai" in badge_a11y.lower(),
          "HTTP %s, label=%r a11y=%r, size=%d B" % (
              code, (web_badge or {}).get("label"), badge_a11y, len(body)))
    check("WEB AI disclosure in combined mask for idiOwHh3pwM",
          code == 200 and web_block and "15447836" in body,
          "HTTP %s, block=%s, link=%s, size=%d B" % (
              code, web_block, "15447836" in body, len(body)))

    # 6. Transcript from caption baseUrl
    code, body, err = post(WWW, "player", ANDROID_CLIENT, player_body(VIDEO), ANDROID_HEADERS)
    answer = parse(body)
    tracks = (((answer or {}).get("captions") or {}).get("playerCaptionsTracklistRenderer") or {}).get(
        "captionTracks") or []
    base_url = None
    for track in tracks:
        if track.get("languageCode") == "en" and track.get("kind") != "asr":
            base_url = track.get("baseUrl")
            break
    if base_url is None and tracks:
        base_url = tracks[0].get("baseUrl")
    code, body, err = curl("GET", base_url, headers={"User-Agent": ANDROID_UA}) if base_url else (0, "", "")
    segments = body.count("<p ") + body.count("<text ")
    check("transcript via caption baseUrl", code == 200 and segments > 0,
          "HTTP %s, segments=%d" % (code, segments))

    # 7. Search
    code, body, err = post(WWW, "search", ANDROID_CLIENT, {"query": "cats"}, ANDROID_HEADERS)
    compact = body.count('"compactVideoRenderer"')
    check("search returns video rows", code == 200 and compact > 0,
          "HTTP %s, compactVideoRenderer=%d" % (code, compact))

    # 8. Comments, two pages
    mask_headers = dict(ANDROID_HEADERS)
    mask_headers["X-Goog-FieldMask"] = COMMENT_MASK
    code, body, err = post(WWW, "next", ANDROID_CLIENT, {"videoId": VIDEO}, mask_headers)
    answer = parse(body)
    token = None
    for panel in (answer or {}).get("engagementPanels") or []:
        renderer = panel.get("engagementPanelSectionListRenderer") or {}
        if renderer.get("panelIdentifier") != "comment-item-section":
            continue
        for item in ((renderer.get("content") or {}).get("sectionListRenderer") or {}).get(
                "continuations") or []:
            data = item.get("reloadContinuationData") or item.get("nextContinuationData") or {}
            if data.get("continuation"):
                token = data["continuation"]
                break
    page1 = 0
    page2 = 0
    has_more = False
    if token:
        code, body, err = post(WWW, "next", ANDROID_CLIENT, {"continuation": token}, ANDROID_HEADERS)
        page1 = body.count('"commentEntityPayload"')
        answer = parse(body)
        next_token = None
        for key, value in walk(answer):
            if key == "nextContinuationData" and isinstance(value, dict) and value.get("continuation"):
                next_token = value["continuation"]
                break
        has_more = bool(next_token)
        if next_token:
            code, body, err = post(WWW, "next", ANDROID_CLIENT, {"continuation": next_token}, ANDROID_HEADERS)
            page2 = body.count('"commentEntityPayload"')
    check("comments and pagination", page1 > 0 and page2 > 0 and has_more,
          "page1=%d, page2=%d, hasMore=%s" % (page1, page2, has_more))

    # 9. resolve_url and updated_metadata
    code, body, err = post(WWW, "navigation/resolve_url", ANDROID_CLIENT,
                           {"url": "https://www.youtube.com/watch?v=" + VIDEO}, ANDROID_HEADERS)
    answer = parse(body)
    resolved_id = (((answer or {}).get("endpoint") or {}).get("watchEndpoint") or {}).get("videoId")
    check("resolve_url", code == 200 and resolved_id == VIDEO, "videoId=%s" % resolved_id)

    code, body, err = post(WWW, "updated_metadata", ANDROID_CLIENT, {"videoId": VIDEO}, ANDROID_HEADERS)
    check("updated_metadata", code == 200 and "responseContext" in body, "HTTP %s" % code)

    # 10. Readable error message from HTTP 400
    code, body, err = post(WWW, "get_transcript", ANDROID_CLIENT, {"params": "x"}, ANDROID_HEADERS)
    message = (((parse(body) or {}).get("error") or {}).get("message")) or ""
    check("HTTP error body is readable", code == 400 and len(message) > 0,
          "HTTP %s, message=%r" % (code, message))

    passed = sum(1 for item in results if item)
    print("\nSummary: %d/%d checks passed" % (passed, len(results)))
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
