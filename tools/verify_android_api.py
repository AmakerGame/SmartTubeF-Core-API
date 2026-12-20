"""Check the InnerTube API with the official YouTube for Android app data.

Usage:
    python verify_android_api.py [videoId] [--json out.json]

Sends POST /youtubei/v1/player with the client name, version, key, headers and
user agent of com.google.android.youtube 21.49.128. Prints the playability
status, the number of formats and whether the answer is SABR-only.
"""

import gzip
import json
import sys
import urllib.request

CLIENT_VERSION = "21.49.128"
API_KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w"
URL = "https://www.youtube.com/youtubei/v1/player?key=" + API_KEY
PACKAGE = "com.google.android.youtube"
UA = (PACKAGE + "/" + CLIENT_VERSION +
      " (Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip")


def build_body(video_id):
    return {
        "context": {
            "client": {
                "clientName": "ANDROID",
                "clientVersion": CLIENT_VERSION,
                "androidSdkVersion": 30,
                "osName": "Android",
                "osVersion": "11",
                "deviceMake": "samsung",
                "deviceModel": "SM-S908E",
                "userAgent": UA,
                "hl": "en",
                "gl": "US",
                "utcOffsetMinutes": 0,
            },
            "user": {"enableSafetyMode": False, "lockedSafetyMode": False},
        },
        "videoId": video_id,
        "contentCheckOk": True,
        "racyCheckOk": True,
        "playbackContext": {
            "contentPlaybackContext": {"html5Preference": "HTML5_PREF_WANTS"}
        },
    }


def main():
    video_id = "dQw4w9WgXcQ"
    out_path = None
    args = sys.argv[1:]
    i = 0
    while i < len(args):
        if args[i] == "--json":
            out_path = args[i + 1]
            i += 2
        else:
            video_id = args[i]
            i += 1

    data = json.dumps(build_body(video_id)).encode("utf-8")
    request = urllib.request.Request(URL, data=data, method="POST")
    request.add_header("Content-Type", "application/json; charset=UTF-8")
    request.add_header("User-Agent", UA)
    request.add_header("X-Youtube-Client-Name", "3")
    request.add_header("X-Youtube-Client-Version", CLIENT_VERSION)
    request.add_header("Accept-Encoding", "gzip")

    with urllib.request.urlopen(request, timeout=30) as response:
        raw = response.read()
        if response.headers.get("Content-Encoding") == "gzip":
            raw = gzip.decompress(raw)
        print("HTTP:", response.status, "bytes:", len(raw))

    result = json.loads(raw.decode("utf-8"))
    status = result.get("playabilityStatus", {})
    print("video:", video_id)
    print("status:", status.get("status"), "reason:", status.get("reason"))

    streaming = result.get("streamingData", {})
    formats = streaming.get("formats", [])
    adaptive = streaming.get("adaptiveFormats", [])
    print("formats:", len(formats), "adaptive:", len(adaptive))
    print("serverAbrStreamingUrl:", "serverAbrStreamingUrl" in streaming)

    direct = [f for f in formats + adaptive if f.get("url")]
    print("formats with direct URL:", len(direct))
    print("attestation:", "attestation" in result)

    if out_path:
        with open(out_path, "w", encoding="utf-8") as handle:
            json.dump(result, handle, ensure_ascii=False)
        print("saved:", out_path)


if __name__ == "__main__":
    main()
