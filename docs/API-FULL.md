# Повний API YouTube Android 21.49.128

Дослідження приватного API InnerTube за офіційним APK.
Дата: 14.12.2026. APK: `original/youtube-21-49-128.apk` (218 МБ, 8 dex).

Джерела даних:

1. Таблиця рядків усіх `classes*.dex` (296 254 рядки) — див. `tools/dump_dex_strings.py`.
2. `resources.arsc` — 204 287 рядків ресурсів (`aapt2 dump strings`).
3. Живі запити до API — див. `tools/probe_api.py`.

---

## 1. Транспорт

| Параметр | Значення |
|---|---|
| Хости | `https://youtubei.googleapis.com`, `https://www.youtube.com/youtubei/v1` |
| Sandbox | `green-`, `release-`, `test-youtubei.sandbox.googleapis.com` |
| Завантаження | `https://upload.youtube.com/upload/youtubei` |
| Ключ застосунку | `AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w` |
| Формат тіла в застосунку | protobuf, `youtube.api.pfiinnertube.YoutubeApiInnertube` |
| Формат тіла у форку | JSON (той самий endpoint, той самий результат) |
| Стиснення | `Accept-Encoding: gzip` |

Заголовки:

```
X-Youtube-Client-Name: 3
X-Youtube-Client-Version: 21.49.128
X-GOOG-API-FORMAT-VERSION: 2
X-Goog-Visitor-Id: <visitorData>
User-Agent: com.google.android.youtube/21.49.128 (Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip
Content-Type: application/json; charset=UTF-8
```

Додатково застосунок уміє `X-Goog-FieldMask` — сервер повертає тільки
перелічені поля. Живі заміри: `next` з ~1.7 МБ зменшується до ~20–170 КБ
(залежить від відео), а запит токена коментарів — до ~0.4 КБ.

У dex знайдено 8 ключів `AIza…`: основний, Cast, Kids, Music, upload та інші.

## 2. Контекст клієнта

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

Класи контексту в APK: `InnertubeContext$InnerTubeContext`,
`InnertubeContext$ClientInfo`, `InnertubeContext$ClickTrackingInfo`.

## 3. Методи API

Методи, рядки яких є в dex (у дужках — кількість збігів):

| Метод | Призначення | Перевірено живим запитом |
|---|---|---|
| `player` | дані відео, формати, атестація | так |
| `next` | сторінка перегляду: назва, канали, рекомендації | так |
| `browse` | головна, канал, плейлист, налаштування | так |
| `search` | пошук | так |
| `guide` | ліве меню | ні |
| `get_watch` | початок перегляду (історія) | ні |
| `get_transcript` | субтитри у вигляді тексту | ні (потрібен `params`) |
| `updated_metadata` | оновлення метаданих під час перегляду | ні |
| `navigation/resolve_url` | розбір посилання | ні |
| `visitor_id` | видача `visitorData` | ні |
| `log_event` | телеметрія | ні |
| `att/get` | завдання атестації | ні |
| `comment/create_comment` | коментар | ні |
| `live_chat/get_live_chat` | чат трансляції | ні |
| `playlist/get_add_to_playlist` | додати в плейлист | ні |
| `share/get_share_panel` | панель «Поділитися» | ні |
| `subscription/subscribe` | підписка | ні |
| `reel/reel_watch_sequence` | послідовність Shorts | ні |
| `reel/reel_item_watch` | один Shorts | ні |

Перевірені відповіді:

- `player` → `responseContext, playabilityStatus, streamingData, playbackTracking, videoDetails, playerConfig, storyboards, trackingParams, attestation, endscreen, playerSettingsMenuData, playerOverlayLayerRenderers, adBreakHeartbeatParams, playerCueRangeSet, frameworkUpdates` (+ `captions`, коли є субтитри);
- `next` → `responseContext, contents, currentVideoEndpoint, trackingParams, playerOverlays, videoReporting, onResponseReceivedEndpoints, engagementPanels, pageVisualEffects, frameworkUpdates`;
- `browse` → `responseContext, contents, header, trackingParams, disableScrollyTabs, disableScrollyToolbar, onCacheInvalidated, frameworkUpdates`;
- `search` → `responseContext, estimatedResults, contents, trackingParams, header, displayBottomSheetSearchFilter`.

## 4. Відповідь `player`

`videoDetails`: `videoId, title, lengthSeconds, keywords, channelId, isOwnerViewing,
shortDescription, isCrawlable, thumbnail, allowRatings, viewCount, author,
isPrivate, isUnpluggedCorpus, isLiveContent, isTvfilmVideo`.

`streamingData`: `expiresInSeconds, formats, adaptiveFormats, serverAbrStreamingUrl`.

`playabilityStatus`: `status, playableInEmbed, offlineability, pictureInPicture, miniplayer, contextParams`.

`attestation.playerAttestationRenderer.challenge` — рядок виду
`a=6&a2=1&b=...&c=...&d=3&e=<videoId>&c5a=1&c5b=yt_player_ias&hh=...`.

Нові блоки, яких не було в старих клієнтах:
`playerSettingsMenuData`, `playerOverlayLayerRenderers`, `playerCueRangeSet`,
`adBreakHeartbeatParams`, `frameworkUpdates`.

### Формати

ANDROID 21.49.128 віддає прямі посилання тільки для progressive-форматів
(зазвичай 360p). Adaptive-формати мають `initRange`, `indexRange`,
`contentLength`, але **без `url`**. Відео йде через `serverAbrStreamingUrl` (SABR).

Приклад adaptive-формату (без URL):

```json
{"itag": 137, "mimeType": "video/mp4; codecs=\"avc1.640028\"", "bitrate": 1420429,
 "width": 1920, "height": 1080, "quality": "hd1080", "qualityLabel": "1080p",
 "initRange": {"start": "0", "end": "741"}, "contentLength": "236220631",
 "qualityOrdinal": "QUALITY_ORDINAL_1080P"}
```

## 5. Новий UI-шар: Elements

Головна зміна 21.x: сторінка перегляду більше не збирається з класичних
renderer-ів (`videoSecondaryInfoRenderer`, `compactVideoRenderer` у dex немає).
Сервер надсилає готові моделі, а застосунок малює їх рушієм Elements.

Шлях у відповіді `next`:

```
contents.singleColumnWatchNextResults.results.results.contents[0]
  .slimVideoMetadataSectionRenderer.contents[0]
  .elementRenderer.newElement.type.componentType.model.videoMetadataModel
```

Далі модель `videoMetadataViewModel`: `title`, `onTap`, `expandButtonData`,
`videoSubtitle.videoSubtitleViewModel` (`viewCount`, `uploadTimeEntity`,
`badgesTextData`, `prefixedBadges`), `videoMetadataStyle`.

Інші моделі того ж шару: `videoActionBarModel`, `compactChannelBarModel`,
`videoWithContextModel`, `videoMetadataCarouselModel`, `lockupViewModel`.
У dex — сотні назв `*ViewModel` і `*Model`.

### Живі оновлення

`frameworkUpdates` містить:

- `entityBatchUpdate.mutations` — зміни сутностей (у тесті 14 штук);
- `elementUpdate.updates[].templateUpdate` — шаблон UI:
  `identifier` виду `error_message.eml-fe|458f4256a3671fd8`,
  `serializedTemplateConfig` (base64), `dependencies`, `templateType: TEMPLATE_TYPE_EKO`.

Це означає: частину інтерфейсу задає сервер шаблонами, без оновлення застосунку.

### Експерименти

Одна відповідь `next` містила **4 175** ключів у `context.*.experiments`
(`enableModernButtons`, `enableRoundedBadgesForServer`, `enableModernTypeComponentsServer` тощо).
Прапорці приходять із сервера, а не з APK.

## 6. Значок «зроблено ШІ»

### 6.1. Чип «AI» біля назви відео (ANDROID)

Знайдено у живій відповіді `next` для відео `ubI47E4roVs`.

Точний шлях:

```
contents.singleColumnWatchNextResults.results.results.contents[0]
 .slimVideoMetadataSectionRenderer.contents[0]
 .elementRenderer.newElement.type.componentType.model.videoMetadataModel
 .viewModel.videoMetadataViewModel.videoSubtitle.videoSubtitleViewModel
 .prefixedBadges[0].badgeViewModel
```

Вміст:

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

Отже, в Android-застосунку це не окремий renderer, а `badgeViewModel` з
`badgeText: "AI"` і `badgeStyle: "BADGE_METADATA"`. Текст і стиль — дані сервера.
Форк має читати їх, а не шукати фіксовану назву класу.

### 6.2. Повний текст «Made with AI»

Повний підпис живе в панелі опису:

```
engagementPanels[].engagementPanelSectionListRenderer.content
  .structuredDescriptionContentRenderer.items[]
  .howThisWasMadeSectionViewModel
```

Поля:

```json
{
  "sectionTitle": { "content": "How this was made" },
  "bodyHeader": { "content": "Made with AI" },
  "bodyText": {
    "content": "Sounds or visuals were altered or fully generated. Learn more",
    "commandRuns": [{ "startIndex": 51, "length": 10,
      "onTap": { "innertubeCommand": { "urlEndpoint": {
        "url": "//support.google.com/youtube/answer/15447836?hl=en" }}}}]
  },
  "styleRuns": [{ "startIndex": 51, "length": 10, "fontColor": 4278607828 }]
}
```

Посилання завжди веде на статтю `youtube/answer/15447836`.
Старіший заголовок — `Altered or synthetic content`.

У відповіді ANDROID ця панель не приходить разом із `next`. Застосунок
відкриває її окремо: `showEngagementPanelEndpoint.panelIdentifier =
"video-description-ep-identifier"` (так само робить натиск на назву й «...more»).
Вміст панелі вище отримано від клієнта `WEB` з тим самим `next`.

Ідентифікатори панелей у dex:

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

### 6.3. Інші AI-можливості в APK

Рядки з dex (доказ, що функція є в застосунку):

- пошук: `SEARCH_PAGE_TYPE_AI_SEARCH`, `SEARCH_PAGE_TYPE_UNPLUGGED_AI_SEARCH`,
  `STYLE_AI_MODE_CHIP`, `STYLE_AI_CUSTOMIZED_FEED_CHIP`,
  `CONSENTFLOW_SEARCH_AI_MODE_VSH`, `CONSENTFLOW_SEARCH_AI_MODE_WAA`,
  `AiSearchHeaderController`, `ENGAGEMENT_TYPE_ASK_SEARCH`;
- згода: `GEN_AI_LEGAL_STATE_IS_ACCEPTED / DECLINED / UNSPECIFIED`;
- створення: `CREATION_FEATURE_AI_PLAYGROUND`,
  `GENERATIVE_VIDEO_EDITING_FEATURE_TYPE_AI_MONTAGE`,
  `..._CHAT_TO_EDIT`, `..._REIMAGINE`, `..._VIBE_EDIT`,
  `..._REFERENCE_TO_VIDEO`, `..._EFFECTS_REFERENCE_TO_VIDEO`,
  `MEDIA_GENERATION_SURFACE_TYPE_AI_MONTAGE_SHORTS`,
  `INTERACTIVE_STICKER_TYPE_GEN_AI`,
  `NOTIFICATION_TYPE_MEDIAGEN_AI_CREATION_READY`;
- асистент: `AssistantConnector`, `AssistantQueryCommandResolver`,
  `EMBEDDED_ASSISTANT`, `CUSTOM_UI_TYPE_GEMINI_CAMPAIGN`.

Бейджі й підписи AI не мають окремих рядків у `resources.arsc`: їхній текст
завжди приходить із сервера.

## 7. Бейджі

Класичних `metadataBadgeRenderer` у відповіді вже немає. Замість них:

- `badgeViewModel` (Elements): `badgeText`, `badgeStyle`, `iconName`,
  `modernizeMetadataBadge`, `accessibilityContext.label`;
- `thumbnailBadgeViewModel` — для мініатюр (тривалість, LIVE);
- старі `metadataBadgeRenderer` — тільки в сумісних відповідях.

Відомі значення стилю: `BADGE_METADATA` (підпис), інші стилі задає сервер.
Іконки — за назвою: `yt_outline_info_circle_black_24`, `YTICON_FILL_VERIFIED_BADGE_S12`,
`YTICON_FILL_AUDIO_BADGE_S24`, `OFFICIAL_ARTIST_BADGE`.

Прапорець `enableRoundedBadgesForServer` керує виглядом (заокруглення).

## 8. SABR, PoToken, атестація

- `streamingData.serverAbrStreamingUrl` — адреса SABR.
- Конфігурація: `MediaCommonConfigOuterClass$MediaUstreamerRequestConfig`,
  `ServerPlaybackStartConfig`, `ServerReadaheadConfig`,
  `MediaFetchColdConfig`, `MediaFetchHotConfig`, `NextRequestPolicy`,
  `PlaybackStartPolicy`, `ManifestlessWindowedLiveConfig`.
- Шаблон: `xwrapper;platypusOnlineCache;platypusOfflineCache;bufferManager;videoId;poToken;tokenManager;watchEndpointUstreamerConfig`.
- PoToken: `com.google.android.gms.potokens.internal.IPoTokensService`,
  `DroidGuard`, `OnPoTokenMintedCallback` — потрібні Play Services.
- Атестація: `RealTimeAttestation`, `KeyAttestationManager`,
  `AttestationClient`, `DelayedAttestationChallengeController`, endpoint `att/get`.
- C2PA (позначки походження відео): `libc2pa_embedder.so`, `libc2pajni_prod.so`,
  `C2paCertificateManager`, `enableC2paManifestEmbedding`, протоколи `com/google/protos/c2pa/`.

Без Play Services PoToken і атестацію не отримати. Для форку це означає:
SABR-потік не гарантований, потрібен резервний клієнт із прямими URL.

## 9. Інші частини API

- Shorts: `reel/reel_watch_sequence`, `reel/reel_item_watch`,
  `InnertubeGetReelItemWatchService`, `SabrSeek`, `SabrLiveMetadata`.
- Реклама: `adBreakHeartbeatParams`, `playerOverlayLayerRenderers`,
  `AdBreakRenderer`, `AdSlotRenderer`, `BelowPlayerImmersiveAdLayoutRenderer`.
- Трансляції: `live_chat/get_live_chat`, `ManifestlessWindowedLiveConfig`,
  `LivePlayerConfig`.
- Субтитри: `get_transcript`, `captions`, `CaptionTrackEntityModel`.
- Коментарі: `comment/create_comment`, `comment-item-section` (панель коментарів).
- Акаунт: OAuth-вхід, `account/accounts_list`, `account/account_menu` (рядки є,
  endpoint у відповіді не перевірено). Для сторонніх клієнтів практичний шлях —
  TV-клієнт і пристрій-код.

## 10. Що це означає для форку

1. Парсити `next` треба за моделями Elements, а не за старими renderer-ами.
   Класичні renderer-и лишити як запасний шлях.
2. Значок AI: шукати `badgeViewModel` з `badgeText == "AI"` (і `BADGE_METADATA`)
   у `prefixedBadges`; показувати чип біля назви.
3. Повний підпис: відкривати панель опису (`video-description-ep-identifier`)
   і читати `howThisWasMadeSectionViewModel`; перевіряти посилання на
   `answer/15447836`, бо текст локалізований.
4. Текст бейджів не перекладати й не хардкодити — брати з сервера.
5. Для відтворення: SABR або резервний клієнт із прямими URL.

## 11. Як повторити

Команди запускати з теки `fork/youtubeapiandroid`.

```bash
# рядки dex
python tools/dump_dex_strings.py <тека з classes*.dex> dex_strings.txt

# живі запити
python tools/probe_api.py player dQw4w9WgXcQ
python tools/probe_api.py next ubI47E4roVs
python tools/probe_api.py next ubI47E4roVs --web

# ресурси
aapt2 dump strings original/youtube-21-49-128.apk > res_strings.txt
```

`probe_api.py` друкує ключі відповіді, формати, бейджі, значок AI і підпис
«Made with AI».

## 12. Оновлення API-ядра (15.12.2026)

Живі перевірки через `curl` (`python tools/verify_core_api.py`): 15/15 PASS.
Що знайдено і виправлено в `api-android/`:

| Знахідка | Наслідок для коду |
|---|---|
| `X-Goog-Api-Format-Version: 2` приймається з JSON-тілом | заголовок тепер надсилається (раніше був лише константою) |
| `responseContext.visitorData` приходить у відповідях | клієнт читає, зберігає в `VisitorStore`, надсилає назад |
| обидва хости `www.youtube.com` і `youtubei.googleapis.com` дають HTTP 200 | другий хост — запасний при помилці мережі |
| HTTP 400/помилки містять `error.message` | `InnerTubeException` читає тіло і показує текст сервера |
| `next` ANDROID 21.49.128: adaptive без `url`, тільки SABR | `getPlayer` бере форматы з `IOS` або `ANDROID_VR` |
| `IOS` 20.47.4: 27/27 adaptive з прямими URL | резервний клієнт `ClientType.IOS` |
| `ANDROID_VR` 1.62.27: 26/26 adaptive з прямими URL | другий резервний клієнт |
| `WEB` `next` з field mask віддає `howThisWasMadeSectionViewModel` (2.7 КБ) | `getAiDisclosure` для «Made with AI» |
| `get_transcript` для ANDROID: HTTP 400 `Precondition check failed.` | транскрипт через `captionTracks[].baseUrl` (XML `<p t= d=>`) |
| `next` з mask для `ubI47E4roVs`: `badgeViewModel` «AI» | `WatchInfo.aiBadge` |
| канал у панелі: `channelBarHeaderViewModel.attributedTitle` або `.title` | читаються обидва поля + `channelId` |
| коментарі: `engagementPanels` → `sectionListRenderer.continuations` → `next` continuation | перша сторінка 22, друга 22; `commentEntityPayload` у `frameworkUpdates` |
| `navigation/resolve_url` → `endpoint.watchEndpoint.videoId` | `ResolvedUrl` |
| пошук ANDROID 21.49.128: `compactVideoRenderer` (14 рядків на «cats») | `SearchItem` |

Команда перевірки: `python tools/verify_core_api.py` (у теці `fork/youtubeapiandroid`).

## 13. Веб-версія YouTube і значок «AI» (15.12.2026)

Перевірено на відео `idiOwHh3pwM` (є значок AI у веб-версії) і `dQw4w9WgXcQ`
(без значка) через `python tools/probe_web.py idiOwHh3pwM` і
`python tools/probe_web_masks.py`.

### 13.1. Веб-сторінка watch

`https://www.youtube.com/watch?v=idiOwHh3pwM` (HTML ~1.5 МБ, `ytInitialData`):

- значок `AI` у `videoPrimaryInfoRenderer.badges[]`:
  `metadataBadgeRenderer` з `label: "AI"`, `icon.iconType: "INFO"`,
  `style: "BADGE_STYLE_TYPE_SIMPLE"`,
  `accessibilityData.label: "AI: Content was made with AI"`;
- блок `howThisWasMadeSectionViewModel`: `sectionTitle: "How this was made"`,
  `bodyHeader: "Made with AI"`,
  `bodyText: "Sounds or visuals were altered or fully generated. Learn more"`,
  посилання `https://support.google.com/youtube/answer/15447836?hl=en`.

### 13.2. InnerTube WEB `next`

| Запит | Розмір | Значок AI | Блок Made with AI |
|---|---:|---|---|
| `WEB next` без маски | ~541 КБ | так (`metadataBadgeRenderer`) | так |
| Маска `videoPrimaryInfoRenderer.badges` | ~0.5 КБ | так | ні |
| Маска `videoPrimaryInfoRenderer` | ~17 КБ | так | ні |
| Маска `videoPrimaryInfoRenderer` + `videoOwnerRenderer.title/browseId` + AI-блок | ~19 КБ | так | так |
| Маска `slimVideoMetadataSectionRenderer` (ANDROID-шлях) | 16 байт (`{}`) | ні | ні |

Важливо: шлях ANDROID Elements (`slimVideoMetadataSectionRenderer`) не працює
для WEB — повертається порожній об'єкт. Для WEB треба класичні renderers.

`videoPrimaryInfoRenderer` не завжди лежить у `contents[0]`: у `dQw4w9WgXcQ`
перед ним є порожній слот (`contents[1]`), тому `WatchInfo` шукає renderer
рекурсивно, а не за фіксованим індексом.

### 13.3. ANDROID `next` для `idiOwHh3pwM`

- ANDROID `next` з маскою `slimVideoMetadataSectionRenderer` (~61–167 КБ)
  повертає `prefixedBadges[].badgeViewModel` з `badgeText: "AI"`;
- ANDROID `next` з маскою AI-панелі повертає порожній об'єкт: блок
  «Made with AI» доступний тільки через WEB;
- ANDROID_VR повертає коротку сторінку без значків AI.

### 13.4. Що додано в API

- `WebInfo` — результат одного WEB-запиту: `WatchInfo` + `AiDisclosure`;
- `SmartTubeCore.getWebInfo(videoId)` і `getWatchWeb(videoId)`;
  результат кешується разом з `getAiDisclosure(videoId)`;
- `WatchInfo` читає і Elements (`badgeViewModel`), і веб-`metadataBadgeRenderer`,
  включно з `accessibilityData.label`;
- `Badge.isAiBadge()` додатково впізнає підпис `made with AI` в accessibility;
- `probe_web.py`, `probe_web_masks.py` — інструменти дослідження веб-версії;
- `verify_core_api.py` — 18/18 PASS, додано перевірки веб-сторінки, веб-значка
  AI та блоку «Made with AI» для `idiOwHh3pwM`.

### 13.5. Застосунок

`ApiCoreManager.loadVideoExtras` тепер бере `getWebInfo(videoId)`: один WEB-запит
дає підпис «Made with AI» і веб-значок AI. Якщо блоку немає, а значок AI є,
показується локалізований підпис «Made with AI». Усі 49 локалей `common`
мають повний набір рядків (перекладено 26 нових рядків API).
