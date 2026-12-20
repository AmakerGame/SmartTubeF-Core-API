# YouTube API: analysis of official APK 21.49.128

Study of APK `youtube-21-49-128.apk` and the private InnerTube API.
Date: 2026-12-14.

> Full API overview, including the new Elements layer and the "Made with AI" badge,
> is in [API-FULL.md](API-FULL.md).

## 1. What kind of APK this is

| Field | Value |
|---|---|
| Package | `com.google.android.youtube` |
| Version | `21.49.128` (versionCode 1561319616) |
| minSdk | 29 (Android 10) |
| targetSdk | 37 (Android 17, DEV) |
| Size | 218 MB, 16,969 files, 8 dex |

The app does not use the public YouTube Data API v3. It works with the private InnerTube API.

## 2. Network layer

### Hosts

Strings found in dex:

- `https://youtubei.googleapis.com`
- `https://www.youtube.com/youtubei/v1` (base path `youtubei/v1`)
- sandbox: `green-`, `release-`, `test-youtubei.sandbox.googleapis.com`
- `https://upload.youtube.com/upload/youtubei` (uploads)

### Headers

| Header | Value |
|---|---|
| `X-Youtube-Client-Name` | `3` (ANDROID) |
| `X-Youtube-Client-Version` | `21.49.128` |
| `X-GOOG-API-FORMAT-VERSION` | `2` (in the app) |
| `X-Goog-Visitor-Id` | visitor data |
| `User-Agent` | `com.google.android.youtube/21.49.128 (...)` |

### API key

`AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w` — the Android app key.
There are 7 more keys in dex for other Google services (Cast, Kids, Music, etc.).

### Request body

The official app sends **protobuf** (`application/x-protobuf`,
`youtube.api.pfiinnertube.YoutubeApiInnertube`). Context classes:
`InnertubeContext$ClientInfo`, `InnertubeContext$InnerTubeContext`.

JSON was chosen for the fork: it is accepted by the same endpoint and gives the same result.
Verified with a request to `/player` — status `OK`.

## 3. ANDROID client context

Fields sent by the app (verified with a live request):

```json
"context": {
  "client": {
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
    "visitorData": "..."
  },
  "user": { "enableSafetyMode": false, "lockedSafetyMode": false }
}
```

User-Agent format (strings `(Linux; U; Android `, ` Build/`, `; gzip` in dex):

```
com.google.android.youtube/<version> (Linux; U; Android <release>; <lang_country>; <model> Build/<buildId>) gzip
```

## 4. Main conclusion: SABR only

Live request `POST /youtubei/v1/player` with ANDROID 21.49.128 data:

- HTTP 200, status `OK`;
- 1 progressive format (360p, has a direct `url`) and 29 adaptive formats;
- **no adaptive format has a direct `url`**;
- the response contains `streamingData.serverAbrStreamingUrl` (SABR);
- there is a block `attestation.playerAttestationRenderer.challenge`.

So the official Android client no longer returns direct DASH links.
The fork must play via SABR (ustreamer) or take URLs from another client
(`TV`, `WEB_EMBEDDED_PLAYER`, `VISIONOS`).

## 5. SABR / Ustreamer

Classes and strings found:

- `MediaCommonConfigOuterClass$MediaUstreamerRequestConfig`
- `PLATYPUS_*` (playback engine), `PlatypusOnesie`
- `SabrSeekOuterClass$SabrSeek`, `SabrLiveProtos$SabrLiveMetadata`
- telemetry: `sabr.reloadloop`, `sabr.mismatch`, `sabr.badpartialsegment`

Ustreamer config template from dex (field order):

```
xwrapper;platypusOnlineCache;platypusOfflineCache;bufferManager;videoId;poToken;tokenManager;watchEndpointUstreamerConfig
```

So the SABR request is bound to `videoId` and `poToken`.

## 6. PoToken and attestation

- `com.google.android.gms.potokens.internal.IPoTokensService` — Play Services service for PoToken;
- `DroidGuard` (`com.google.ccc.abuse.droidguard.DroidGuard`) — token generation on device;
- `PoTokens.API`, `OnPoTokenMintedCallback`, `xwrapper;...;poToken`;
- `AttestationClient`, `KeyAttestationManager`, `RealTimeAttestation`,
  `Request failed for attestation challenge`.

No PoToken was needed for the `/player` request. For the SABR/GVS stream the token is required,
and it cannot be obtained without Play Services and DroidGuard. This is the main limitation
for third-party clients.

## 7. What was done in the fork

```
api-android/src/main/java/com/eds/smarttubef/api/android/
    AndroidClient.java     constants: package, version, key, hosts, headers, UA
    DeviceProfile.java     device data (Samsung S22 Ultra, Android 11, API 30)
    InnerTubeClient.java   player/browse/next/search requests (JSON)
tools/verify_android_api.py   API check with a live request
```

`InnerTubeClient` repeats the app's context, key, headers, and User-Agent.
The body is JSON, not protobuf.

## 8. Plan (completed in `SmartTubeCore`)

1. Parse `player` — `PlayerInfo` (videoDetails, captions, formats, SABR, attestation).
2. Direct URLs without SABR — fallback clients `IOS` and `ANDROID_VR` in `SmartTubeCore.getPlayer`.
3. `visitorData` and `X-Goog-Visitor-Id` — stored in `VisitorStore` and sent.
4. "Made with AI" description panel — `getAiDisclosure` via `WEB` with field mask.
5. Subtitles — `getTranscript` via `captionTracks[].baseUrl`.
6. Still left: account sign-in (OAuth, TV client) and SABR client with PoToken.
7. Web version: `getWebInfo`/`getWatchWeb` read the web `metadataBadgeRenderer`
   (AI badge) and the "Made with AI" block in one WEB request (section 13 in API-FULL.md).

Details are in [API-FULL.md](API-FULL.md), sections 12 and 13.