# Full YouTube API for Android 21.49.128

Study of the private InnerTube API from the official APK.
Date: 2026-12-14. APK: `original/youtube-21-49-128.apk` (218 MB, 8 dex).

Data sources:

1. String table of all `classes*.dex` (296,254 lines) — see `tools/dump_dex_strings.py`.
2. `resources.arsc` — 204,287 resource strings (`aapt2 dump strings`).
3. Live API requests — see `tools/probe_api.py`.

---

## 1. Transport

| Parameter | Value |
|---|---|
| Hosts | `https://youtubei.googleapis.com`, `https://www.youtube.com/youtubei/v1` |
| Sandbox | `green-`, `release-`, `test-youtubei.sandbox.googleapis.com` |
| Uploads | `https://upload.youtube.com/upload/youtubei` |
| App key | `AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w` |
| Body format in the app | protobuf, `youtube.api.pfiinnertube.YoutubeApiInnertube` |
| Body format in the fork | JSON (same endpoint, same result) |
| Compression | `Accept-Encoding: gzip` |

Headers:

```
X-Youtube-Client-Name: 3
X-Youtube-Client-Version: 21.49.128
X-GOOG-API-FORMAT-VERSION: 2
X-Goog-Visitor-Id: <visitorData>
User-Agent: com.google.android.youtube/21.49.128 (Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip
Content-Type: application/json; charset=UTF-8
```

The app also supports `X-Goog-FieldMask` — the server returns only the listed
fields. Live measurements: `next` drops from ~1.7 MB to ~20-170 KB
(depends on the video), and the comments token request drops to ~0.4 KB.

8 `AIza...` keys were found in dex: the main one, Cast, Kids, Music, upload, and others.

## 2. Client context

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

Context classes in the APK: `InnertubeContext$InnerTubeContext`,
`InnertubeContext$ClientInfo`, `InnertubeContext$ClickTrackingInfo`.

## 3. API methods

Methods whose strings exist in dex (number of matches in parentheses):

| Method | Purpose | Verified with a live request |
|---|---|---|
| `player` | video data, formats, attestation | yes |
| `next` | watch page: title, channels, recommendations | yes |
| `browse` | home, channel, playlist, settings | yes |
| `search` | search | yes |
| `guide` | left menu | no |
| `get_watch` | start watching (history) | no |
| `get_transcript` | subtitles as text | no (needs `params`) |
| `updated_metadata` | metadata updates while watching | no |
| `navigation/resolve_url` | parse a link | no |
| `visitor_id` | issue `visitorData` | no |
| `log_event` | telemetry | no |
| `att/get` | attestation task | no |
| `comment/create_comment` | comment | no |
| `live_chat/get_live_chat` | live chat | no |
| `playlist/get_add_to_playlist` | add to playlist | no |
| `share/get_share_panel` | "Share" panel | no |
| `subscription/subscribe` | subscribe | no |
| `reel/reel_watch_sequence` | Shorts sequence | no |
| `reel/reel_item_watch` | one Short | no |

Verified responses:

- `player` -> `responseContext, playabilityStatus, streamingData, playbackTracking, videoDetails, playerConfig, storyboards, trackingParams, attestation, endscreen, playerSettingsMenuData, playerOverlayLayerRenderers, adBreakHeartbeatParams, playerCueRangeSet, frameworkUpdates` (+ `captions` when subtitles exist);
- `next` -> `responseContext, contents, currentVideoEndpoint, trackingParams, playerOverlays, videoReporting, onResponseReceivedEndpoints, engagementPanels, pageVisualEffects, frameworkUpdates`;
- `browse` -> `responseContext, contents, header, trackingParams, disableScrollyTabs, disableScrollyToolbar, onCacheInvalidated, frameworkUpdates`;
- `search` -> `responseContext, estimatedResults, contents, trackingParams, header, displayBottomSheetSearchFilter`.

## 4. `player` response

`videoDetails`: `videoId, title, lengthSeconds, keywords, channelId, isOwnerViewing,
shortDescription, isCrawlable, thumbnail, allowRatings, viewCount, author,
isPrivate, isUnpluggedCorpus, isLiveContent, isTvfilmVideo`.

`streamingData`: `expiresInSeconds, formats, adaptiveFormats, serverAbrStreamingUrl`.

`playabilityStatus`: `status, playableInEmbed, offlineability, pictureInPicture, miniplayer, contextParams`.

`attestation.playerAttestationRenderer.challenge` — a string like
`a=6&a2=1&b=...&c=...&d=3&e=<videoId>&c5a=1&c5b=yt_player_ias&hh=...`.

New blocks absent in older clients:
`playerSettingsMenuData`, `playerOverlayLayerRenderers`, `playerCueRangeSet`,
`adBreakHeartbeatParams`, `frameworkUpdates`.

### Formats

ANDROID 21.49.128 returns direct links only for progressive formats
(usually 360p). Adaptive formats have `initRange`, `indexRange`,
`contentLength`, but **no `url`**. Video plays through `serverAbrStreamingUrl` (SABR).

Example adaptive format (no URL):

```json
{"itag": 137, "mimeType": "video/mp4; codecs=\"avc1.640028\"", "bitrate": 1420429,
 "width": 1920, "height": 1080, "quality": "hd1080", "qualityLabel": "1080p",
 "initRange": {"start": "0", "end": "741"}, "contentLength": "236220631",
 "qualityOrdinal": "QUALITY_ORDINAL_1080P"}
```

## 5. New UI layer: Elements

The main change in 21.x: the watch page is no longer built from classic
renderers (`videoSecondaryInfoRenderer`, `compactVideoRenderer` are absent from dex).
The server sends ready models, and the app draws them with the Elements engine.

Path in the `next` response:

```
contents.singleColumnWatchNextResults.results.results.contents[0]
  .slimVideoMetadataSectionRenderer.contents[0]
  .elementRenderer.newElement.type.componentType.model.videoMetadataModel
```

Then the model `videoMetadataViewModel`: `title`, `onTap`, `expandButtonData`,
`videoSubtitle.videoSubtitleViewModel` (`viewCount`, `uploadTimeEntity`,
`badgesTextData`, `prefixedBadges`), `videoMetadataStyle`.

Other models of the same layer: `videoActionBarModel`, `compactChannelBarModel`,
`videoWithContextModel`, `videoMetadataCarouselModel`, `lockupViewModel`.
There are hundreds of `*ViewModel` and `*Model` names in dex.

### Live updates

`frameworkUpdates` contains:

- `entityBatchUpdate.mutations` — entity changes (14 in the test);
- `elementUpdate.updates[].templateUpdate` — UI template:
  `identifier` like `error_message.eml-fe|458f4256a3671fd8`,
  `serializedTemplateConfig` (base64), `dependencies`, `templateType: TEMPLATE_TYPE_EKO`.

This means part of the UI is defined by the server via templates, without an app update.

### Experiments

One `next` response contained **4,175** keys in `context.*.experiments`
(`enableModernButtons`, `enableRoundedBadgesForServer`, `enableModernTypeComponentsServer`, etc.).
The flags come from the server, not the APK.

## 6. "Made with AI" badge

### 6.1. "AI" chip near the video title (ANDROID)

Found in a live `next` response for video `ubI47E4roVs`.

Exact path:

```
contents.singleColumnWatchNextResults.results.results.contents[0]
 .slimVideoMetadataSectionRenderer.contents[0]
 .elementRenderer.newElement.type.componentType.model.videoMetadataModel
 .viewModel.videoMetadataViewModel.videoSubtitle.videoSubtitleViewModel
 .prefixedBadges[0].badgeViewModel
```

Contents:

```json
{
  "badgeText": "AI",
  "badgeStyle": "BADGE_METADATA",
  "iconName": "yt_outline_info_circle_black_24",
  "modernizeMetadataBadge": true,
  "rendererContext": { "accessibilityContext": { "label": "AI" } },
  "loggingDirectives": { "trackingParams": "...", "visibility": { "types": "12" } }
}
```

So in the Android app this is not a separate renderer but a `badgeViewModel` with
`badgeText: "AI"` and `badgeStyle: "BADGE_METADATA"`. Text and style are server data.
The fork must read them, not look for a fixed class name.

### 6.2. Full "Made with AI" text

The full label lives in the description panel:

```
engagementPanels[].engagementPanelSectionListRenderer.content
  .structuredDescriptionContentRenderer.items[]
  .howThisWasMadeSectionViewModel
```

Fields:

```json
{
  "sectionTitle": { "content": "How this was made" },
  "bodyHeader": { "content": "Made with AI" },
  "bodyText": {
    "content": "Sounds or visuals were altered or fully generated. Learn more",
    "commandRuns": [{ "startIndex": 51, "length": 10,
      "onTap": { "innertubeCommand": { "urlEndpoint": {
        "url": "//support.google.com/youtube/answer/15447836?hl=en" }}}}]}
  },
  "styleRuns": [{ "startIndex": 51, "length": 10, "fontColor": 4278607828 }]
}
```

The link always points to article `youtube/answer/15447836`.
An older title was `Altered or synthetic content`.

In the ANDROID response this panel does not arrive together with `next`. The app
opens it separately: `showEngagementPanelEndpoint.panelIdentifier =
"video-description-ep-identifier"` (same as clicking the title and "...more").
The panel content above was obtained from the `WEB` client with the same `next`.

Panel identifiers in dex:

```
video-description-ep-identifier
engagement-panel-structured-description
engagement-panel-page-headers-description
engagement-panel-macro-markers-description-chapters
engagement-panel-macro-markers-auto-chapters
engagement-panel-clip-create
engagement-panel-clip-view
engagement-panel-playlist
engagement-panel-timeline-view-consolidated
```

### 6.3. Other AI features in the APK

Strings from dex (proof that the feature exists in the app):

- search: `SEARCH_PAGE_TYPE_AI_SEARCH`, `SEARCH_PAGE_TYPE_UNPLUGGED_AI_SEARCH`,
  `STYLE_AI_MODE_CHIP`, `STYLE_AI_CUSTOMIZED_FEED_CHIP`,
  `CONSENTFLOW_SEARCH_AI_MODE_VSH`, `CONSENTFLOW_SEARCH_AI_MODE_WAA`,
  `AiSearchHeaderController`, `ENGAGEMENT_TYPE_ASK_SEARCH`;
- consent: `GEN_AI_LEGAL_STATE_IS_ACCEPTED / DECLINED / UNSPECIFIED`;
- creation: `CREATION_FEATURE_AI_PLAYGROUND`,
  `GENERATIVE_VIDEO_EDITING_FEATURE_TYPE_AI_MONTAGE`,
  `..._CHAT_TO_EDIT`, `..._REIMAGINE`, `..._VIBE_EDIT`,
  `..._REFERENCE_TO_VIDEO`, `..._EFFECTS_REFERENCE_TO_VIDEO`,
  `MEDIA_GENERATION_SURFACE_TYPE_AI_MONTAGE_SHORTS`,
  `INTERACTIVE_STICKER_TYPE_GEN_AI`,
  `NOTIFICATION_TYPE_MEDIAGEN_AI_CREATION_READY`;
- assistant: `AssistantConnector`, `AssistantQueryCommandResolver`,
  `EMBEDDED_ASSISTANT`, `CUSTOM_UI_TYPE_GEMINI_CAMPAIGN`.

AI badges and labels have no separate strings in `resources.arsc`: their text
always comes from the server.

## 7. Badges

Classic `metadataBadgeRenderer` is no longer in the response. Instead:

- `badgeViewModel` (Elements): `badgeText`, `badgeStyle`, `iconName`,
  `modernizeMetadataBadge`, `accessibilityContext.label`;
- `thumbnailBadgeViewModel` — for thumbnails (duration, LIVE);
- old `metadataBadgeRenderer` — only in compatible responses.

Known style values: `BADGE_METADATA` (label), other styles are defined by the server.
Icons are by name: `yt_outline_info_circle_black_24`, `YTICON_FILL_VERIFIED_BADGE_S12`,
`YTICON_FILL_AUDIO_BADGE_S24`, `OFFICIAL_ARTIST_BADGE`.

The flag `enableRoundedBadgesForServer` controls the look (rounded corners).

## 8. SABR, PoToken, attestation

- `streamingData.serverAbrStreamingUrl` — SABR address.
- Config: `MediaCommonConfigOuterClass$MediaUstreamerRequestConfig`,
  `ServerPlaybackStartConfig`, `ServerReadaheadConfig`,
  `MediaFetchColdConfig`, `MediaFetchHotConfig`, `NextRequestPolicy`,
  `PlaybackStartPolicy`, `ManifestlessWindowedLiveConfig`.
- Template: `xwrapper;platypusOnlineCache;platypusOfflineCache;bufferManager;videoId;poToken;tokenManager;watchEndpointUstreamerConfig`.
- PoToken: `com.google.android.gms.potokens.internal.IPoTokensService`,
  `DroidGuard`, `OnPoTokenMintedCallback` — need Play Services.
- Attestation: `RealTimeAttestation`, `KeyAttestationManager`,
  `AttestationClient`, `DelayedAttestationChallengeController`, endpoint `att/get`.
- C2PA (video origin labels): `libc2pa_embedder.so`, `libc2pajni_prod.so`,
  `C2paCertificateManager`, `enableC2paManifestEmbedding`, protocols `com/google/protos/c2pa/`.

Without Play Services, PoToken and attestation cannot be obtained. For the fork this means:
the SABR stream is not guaranteed; a fallback client with direct URLs is needed.

## 9. Other API parts

- Shorts: `reel/reel_watch_sequence`, `reel/reel_item_watch`,
  `InnertubeGetReelItemWatchService`, `SabrSeek`, `SabrLiveMetadata`.
- Ads: `adBreakHeartbeatParams`, `playerOverlayLayerRenderers`,
  `AdBreakRenderer`, `AdSlotRenderer`, `BelowPlayerImmersiveAdLayoutRenderer`.
- Live streams: `live_chat/get_live_chat`, `ManifestlessWindowedLiveConfig`,
  `LivePlayerConfig`.
- Subtitles: `get_transcript`, `captions`, `CaptionTrackEntityModel`.
- Comments: `comment/create_comment`, `comment-item-section` (comments panel).
- Account: OAuth sign-in, `account/accounts_list`, `account/account_menu` (strings exist,
  the endpoint response was not verified). For third-party clients the practical path is
  the TV client and device code.

## 10. What this means for the fork

1. Parse `next` by Elements models, not by old renderers.
   Keep classic renderers as a fallback path.
2. AI badge: look for `badgeViewModel` with `badgeText == "AI"` (and `BADGE_METADATA`)
   in `prefixedBadges`; show the chip near the title.
3. Full label: open the description panel (`video-description-ep-identifier`)
   and read `howThisWasMadeSectionViewModel`; check the link to
   `answer/15447836`, because the text is localized.
4. Do not translate or hardcode badge text — take it from the server.
5. For playback: SABR or a fallback client with direct URLs.

## 11. How to repeat

Run commands from the `fork/youtubeapiandroid` folder.

```bash
# dex strings
python tools/dump_dex_strings.py <folder with classes*.dex> dex_strings.txt

# live requests
python tools/probe_api.py player dQw4w9WgXcQ
python tools/probe_api.py next ubI47E4roVs
python tools/probe_api.py next ubI47E4roVs --web

# resources
aapt2 dump strings original/youtube-21-49-128.apk > res_strings.txt
```

`probe_api.py` prints response keys, formats, badges, the AI badge, and the
"Made with AI" label.

## 12. API core update (2026-12-15)

Live checks via `curl` (`python tools/verify_core_api.py`): 15/15 PASS.
Found and fixed in `api-android/`:

| Finding | Consequence for code |
|---|---|
| `X-Goog-Api-Format-Version: 2` is accepted with a JSON body | the header is now sent (it was only a constant before) |
| `responseContext.visitorData` arrives in responses | the client reads it, stores it in `VisitorStore`, sends it back |
| both hosts `www.youtube.com` and `youtubei.googleapis.com` return HTTP 200 | the second host is a fallback on network error |
| HTTP 400/errors contain `error.message` | `InnerTubeException` reads the body and shows the server text |
| ANDROID 21.49.128 `next`: adaptive without `url`, only SABR | `getPlayer` takes formats from `IOS` or `ANDROID_VR` |
| `IOS` 20.47.4: 27/27 adaptive with direct URLs | fallback client `ClientType.IOS` |
| `ANDROID_VR` 1.62.27: 26/26 adaptive with direct URLs | second fallback client |
| `WEB` `next` with field mask returns `howThisWasMadeSectionViewModel` (2.7 KB) | `getAiDisclosure` for "Made with AI" |
| `get_transcript` for ANDROID: HTTP 400 `Precondition check failed.` | transcript via `captionTracks[].baseUrl` (XML `<p t= d=>`) |
| `next` with mask for `ubI47E4roVs`: `badgeViewModel` "AI" | `WatchInfo.aiBadge` |
| channel in the panel: `channelBarHeaderViewModel.attributedTitle` or `.title` | both fields are read + `channelId` |
| comments: `engagementPanels` -> `sectionListRenderer.continuations` -> `next` continuation | first page 22, second page 22; `commentEntityPayload` in `frameworkUpdates` |
| `navigation/resolve_url` -> `endpoint.watchEndpoint.videoId` | `ResolvedUrl` |
| search ANDROID 21.49.128: `compactVideoRenderer` (14 rows for "cats") | `SearchItem` |

Check command: `python tools/verify_core_api.py` (in the `fork/youtubeapiandroid` folder).

## 13. Web version of YouTube and the "AI" badge (2026-12-15)

Checked on video `idiOwHh3pwM` (has an AI badge in the web version) and `dQw4w9WgXcQ`
(no badge) via `python tools/probe_web.py idiOwHh3pwM` and
`python tools/probe_web_masks.py`.

### 13.1. Web watch page

`https://www.youtube.com/watch?v=idiOwHh3pwM` (HTML ~1.5 MB, `ytInitialData`):

- badge `AI` in `videoPrimaryInfoRenderer.badges[]`:
  `metadataBadgeRenderer` with `label: "AI"`, `icon.iconType: "INFO"`,
  `style: "BADGE_STYLE_TYPE_SIMPLE"`,
  `accessibilityData.label: "AI: Content was made with AI"`;
- block `howThisWasMadeSectionViewModel`: `sectionTitle: "How this was made"`,
  `bodyHeader: "Made with AI"`,
  `bodyText: "Sounds or visuals were altered or fully generated. Learn more"`,
  link `https://support.google.com/youtube/answer/15447836?hl=en`.

### 13.2. InnerTube WEB `next`

| Request | Size | AI badge | Made with AI block |
|---|---:|---|---|
| `WEB next` without mask | ~541 KB | yes (`metadataBadgeRenderer`) | yes |
| Mask `videoPrimaryInfoRenderer.badges` | ~0.5 KB | yes | no |
| Mask `videoPrimaryInfoRenderer` | ~17 KB | yes | no |
| Mask `videoPrimaryInfoRenderer` + `videoOwnerRenderer.title/browseId` + AI block | ~19 KB | yes | yes |
| Mask `slimVideoMetadataSectionRenderer` (ANDROID path) | 16 bytes (`{}`) | no | no |

Important: the ANDROID Elements path (`slimVideoMetadataSectionRenderer`) does not work
for WEB — an empty object is returned. For WEB the classic renderers are required.

`videoPrimaryInfoRenderer` is not always in `contents[0]`: in `dQw4w9WgXcQ`
there is an empty slot before it (`contents[1]`), so `WatchInfo` searches for the renderer
recursively, not by a fixed index.

### 13.3. ANDROID `next` for `idiOwHh3pwM`

- ANDROID `next` with mask `slimVideoMetadataSectionRenderer` (~61-167 KB)
  returns `prefixedBadges[].badgeViewModel` with `badgeText: "AI"`;
- ANDROID `next` with the AI panel mask returns an empty object: the
  "Made with AI" block is available only via WEB;
- ANDROID_VR returns a short page without AI badges.

### 13.4. What was added to the API

- `WebInfo` — result of one WEB request: `WatchInfo` + `AiDisclosure`;
- `SmartTubeCore.getWebInfo(videoId)` and `getWatchWeb(videoId)`;
  the result is cached together with `getAiDisclosure(videoId)`;
- `WatchInfo` reads both Elements (`badgeViewModel`) and web `metadataBadgeRenderer`,
  including `accessibilityData.label`;
- `Badge.isAiBadge()` additionally recognizes the `made with AI` label in accessibility;
- `probe_web.py`, `probe_web_masks.py` — tools for studying the web version;
- `verify_core_api.py` — 18/18 PASS, added checks for the web page, the web AI badge,
  and the "Made with AI" block for `idiOwHh3pwM`.

### 13.5. App

`ApiCoreManager.loadVideoExtras` now takes `getWebInfo(videoId)`: one WEB request
provides the "Made with AI" label and the web AI badge. If the block is missing but the
AI badge is present, a localized "Made with AI" label is shown. All 49 locales in `common`
have the full set of strings (26 new API strings translated).