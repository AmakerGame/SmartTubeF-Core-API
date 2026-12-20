# SmartTubeF — new API layer (SmartTubeF Core API)

A modern and stable YouTube client for Android TV. This is the fork's core:
its own API layer, then player and UI.

## Fork structure

- `fork/SmartTubeF/` — the app, name `SmartTubeF`, package `com.eds.smarttubef`;
  flavors: `com.eds.smarttubef.beta`, `com.eds.smarttubef.stable`, `com.eds.smarttubef.fdroid`;
- `fork/MediaServiceCoreF/` — media service and modules `youtubeapi`, `mediaserviceinterfaces`;
- `fork/SharedModulesF/` — shared modules (`sharedutils`, etc.);
- `fork/youtubeapiandroid/` — new API layer and API research;
- `original/` — original copies, not modified.

App Java package: `com.eds.smarttubef`, common: `com.eds.smarttubef.common`.
API module package: `com.eds.smarttubef.api.android`.

## Status

The official YouTube 21.49.128 app (`original/youtube-21-49-128.apk`) was studied.

- [docs/API-FULL.md](docs/API-FULL.md) — full API: methods, responses,
  Elements, the "AI" / "Made with AI" badge, SABR, PoToken, new curl findings.
- [docs/API-YOUTUBE-ANDROID.md](docs/API-YOUTUBE-ANDROID.md) — first report
  on transport and the ANDROID client.

## API core `api-android/`

Main class — `SmartTubeCore`. Package `com.eds.smarttubef.api.android`.
No dependencies: only Java, `org.json`, and `HttpURLConnection`.

`SmartTubeCore` methods:

| Method | Returns |
|---|---|
| `getPlayer(videoId)` | `PlayerInfo`: title, description, subtitles, formats, SABR URL; adaptive formats with direct URLs via the fallback `IOS` client |
| `getPlayer(videoId, ClientType)` | same, from the selected client (`ANDROID`, `IOS`, `ANDROID_VR`, `WEB`) |
| `getWatch(videoId)` | `WatchInfo`: title, channel, `channelId`, views, badges, `aiBadge` flag |
| `getAiDisclosure(videoId)` | `AiDisclosure`: `howThisWasMadeSectionViewModel` block, "Made with AI", link `answer/15447836` |
| `getTranscript(videoId[, lang])` | `List<TranscriptSegment>`: subtitle lines with `startMs`, `durationMs` |
| `search(query)` | `List<SearchItem>`: `videoId`, title, channel, duration, views, thumbnail |
| `getComments(videoId)` | `CommentsPage`: first page of comments and `continuation` token |
| `getCommentsPage(continuation)` | `CommentsPage`: next page of comments |
| `resolveUrl(url)` | `ResolvedUrl`: `videoId`, `playlistId`, `browseId`, query, URL |
| `browse(browseId)`, `guide()`, `updatedMetadata(videoId)` | raw API responses |
| `clearCache()` | clears the cache (LRU, 5 min) |

Clients (`ClientType`):

- `ANDROID` — official app 21.49.128 (`com.google.android.youtube`);
  adaptive formats only via SABR;
- `IOS` (20.47.4) and `ANDROID_VR` (1.62.27) — fallbacks that return direct URLs for
  all adaptive formats (verified with live requests);
- `WEB` (2.20261201.01.00) — description panel with "Made with AI" via
  `X-YouTube-Client-Name: 1` and `X-Goog-FieldMask` (response ~0.7 KB).

## Bugs fixed

- The `X-Goog-Api-Format-Version: 2` header was declared but not sent.
  It is now sent and accepted by the server.
- `visitorData` was not persisted. It is now read from `responseContext.visitorData`,
  stored in `VisitorStore`, and sent in `X-Goog-Visitor-Id` and
  `context.client.visitorData`.
- HTTP error text was lost. The error body is now read; `InnerTubeException`
  contains the server code and message (e.g. `Precondition check failed.`).
- No retries or fallback host. Now 3 attempts with a pause and
  `youtubei.googleapis.com` as the second host.
- `next` returned ~1.7 MB. With `X-Goog-FieldMask` the watch page weighs
  ~20-170 KB (depends on the video), and the comments token request ~0.4 KB.
- `get_transcript` for ANDROID returns HTTP 400 `Precondition check failed.`.
  So transcripts are taken from `captions.playerCaptionsTracklistRenderer.captionTracks[].baseUrl`.
- The channel in `next` did not always arrive: two layouts use different fields
  (`attributedTitle` and `title`). Both are now read, plus `channelId`.
- Timeouts, attempt limit, pause between attempts, `utcOffsetMinutes`,
  LRU cache, and `visitorData` persistence across runs via `VisitorStore` were added.

## Usage (Java)

```java
SmartTubeCore core = new SmartTubeCore(DeviceProfile.samsungS22Ultra(), "uk", "UA");

PlayerInfo player = core.getPlayer("dQw4w9WgXcQ");
VideoFormat video = player.bestVideo(1080);   // direct URL, 1080p
VideoFormat audio = player.bestAudio();       // direct URL, audio
VideoFormat progressive = player.bestProgressive(720); // 360p with sound

WatchInfo watch = core.getWatch("ubI47E4roVs");
boolean madeWithAi = watch.aiBadge;            // "AI" chip near the title

AiDisclosure ai = core.getAiDisclosure("ubI47E4roVs");
if (ai.isMadeWithAi()) {
    String header = ai.header;                 // "Made with AI"
    String link = ai.learnMoreUrl;             // .../answer/15447836
}

// Web version: AI badge (metadataBadgeRenderer) and "Made with AI" label in one request
WebInfo web = core.getWebInfo("idiOwHh3pwM");
boolean webAiBadge = web.hasAiBadge();         // true for idiOwHh3pwM
String webHeader = web.aiDisclosure.header;    // "Made with AI"
WatchInfo webWatch = core.getWatchWeb("idiOwHh3pwM");

List<TranscriptSegment> lines = core.getTranscript("dQw4w9WgXcQ", "en");
List<SearchItem> results = core.search("cats");
CommentsPage comments = core.getComments("dQw4w9WgXcQ");
if (comments.hasMore()) {
    CommentsPage next = core.getCommentsPage(comments.continuation);
}
```

A custom `VisitorStore` (for example on top of `SharedPreferences`) can be passed to
the `SmartTubeCore(profile, language, country, store)` constructor.

## Build

`api-android/build.gradle` is a normal Android library (Java 8, no dependencies).
To connect it to the app, add to `settings.gradle`:

```groovy
include ':smarttubef-api'
project(':smarttubef-api').projectDir = new File(rootDir, '../youtubeapiandroid/api-android')
```

and in the app `build.gradle`: `implementation project(':smarttubef-api')`.

Quick compile check without Gradle:

```bash
javac -source 8 -target 8 -cp <android.jar> -d /tmp/classes $(find api-android/src/main/java -name "*.java")
```

## API verification

```bash
python tools/verify_core_api.py        # all core functions via curl
python tools/verify_android_api.py dQw4w9WgXcQ
python tools/probe_api.py next ubI47E4roVs --web
```

`verify_core_api.py` makes live requests via `curl` and prints PASS/FAIL for
each item: ANDROID player, SABR, visitorData, second host, field mask,
AI badge, fallback clients IOS/ANDROID_VR, "Made with AI" panel, subtitles,
search, comments (2 pages), `resolve_url`, `updated_metadata`, error text.

## Integration into the SmartTubeF app

The `:smarttubef-api` module is connected in `fork/SmartTubeF/settings.gradle`; the
dependency is added in `common/build.gradle`. The bridge between the app and the
core is `com.eds.smarttubef.common.misc.ApiCoreManager`:

- builds `SmartTubeCore` from device data, app language, and `ApiData` settings;
- stores `visitorData` in `SharedPreferences` (`smarttubef_api`);
- applies timeout, attempt count, fallback host (`setHostFallbackEnabled`),
  cache, and fallback clients for direct URLs;
- in a background thread loads the video description and the "Made with AI" label
  for the video info dialog.

New settings: **Settings -> SmartTubeF API** (`ApiSettingsPresenter`,
`ApiData`): enable core, direct URLs, AI label, fallback host, timeout,
attempts, cache, and connection test.

Core fix: `PlayerInfo.parse(..., fallbackVideoId)` now fills `videoId` from the
known id when the YouTube response does not contain it.