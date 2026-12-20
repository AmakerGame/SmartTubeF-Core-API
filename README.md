# SmartTubeF — новий API-шар (SmartTubeF Core API)

Сучасний і стабільний клієнт YouTube для Android TV. Це ядро форку:
власний API-шар, далі плеєр і UI.

## Структура форку

- `fork/SmartTubeF/` — застосунок, назва `SmartTubeF`, пакет `com.eds.smarttubef`;
  flavors: `com.eds.smarttubef.beta`, `com.eds.smarttubef.stable`, `com.eds.smarttubef.fdroid`;
- `fork/MediaServiceCoreF/` — медіасервіс і модулі `youtubeapi`, `mediaserviceinterfaces`;
- `fork/SharedModulesF/` — спільні модулі (`sharedutils` тощо);
- `fork/youtubeapiandroid/` — новий API-шар і дослідження API;
- `original/` — вихідні копії, не змінюються.

Java-пакет застосунку: `com.eds.smarttubef`, спільний: `com.eds.smarttubef.common`.
Пакет API-модуля: `com.eds.smarttubef.api.android`.

## Стан

Досліджено офіційний застосунок YouTube 21.49.128 (`original/youtube-21-49-128.apk`).

- [docs/API-FULL.md](docs/API-FULL.md) — повний API: методи, відповіді,
  Elements, значок «AI» / «Made with AI», SABR, PoToken, нові знахідки curl.
- [docs/API-YOUTUBE-ANDROID.md](docs/API-YOUTUBE-ANDROID.md) — перший звіт
  про транспорт і клієнт ANDROID.

## API-ядро `api-android/`

Головний клас — `SmartTubeCore`. Пакет `com.eds.smarttubef.api.android`.
Залежностей немає: тільки Java, `org.json` і `HttpURLConnection`.

Методи `SmartTubeCore`:

| Метод | Що повертає |
|---|---|
| `getPlayer(videoId)` | `PlayerInfo`: назва, опис, субтитри, форматы, SABR-URL; адаптивні формати з прямими URL через резервний клієнт `IOS` |
| `getPlayer(videoId, ClientType)` | те саме від вибраного клієнта (`ANDROID`, `IOS`, `ANDROID_VR`, `WEB`) |
| `getWatch(videoId)` | `WatchInfo`: назва, канал, `channelId`, перегляди, бейджі, прапорець `aiBadge` |
| `getAiDisclosure(videoId)` | `AiDisclosure`: блок `howThisWasMadeSectionViewModel`, «Made with AI», посилання `answer/15447836` |
| `getTranscript(videoId[, lang])` | `List<TranscriptSegment>`: рядки субтитрів із `startMs`, `durationMs` |
| `search(query)` | `List<SearchItem>`: `videoId`, назва, канал, тривалість, перегляди, мініатюра |
| `getComments(videoId)` | `CommentsPage`: перша сторінка коментарів і токен `continuation` |
| `getCommentsPage(continuation)` | `CommentsPage`: наступна сторінка коментарів |
| `resolveUrl(url)` | `ResolvedUrl`: `videoId`, `playlistId`, `browseId`, запит, URL |
| `browse(browseId)`, `guide()`, `updatedMetadata(videoId)` | сирі відповіді API |
| `clearCache()` | очищає кеш (LRU, 5 хв) |

Клієнти (`ClientType`):

- `ANDROID` — офіційний застосунок 21.49.128 (`com.google.android.youtube`);
  adaptive-формати тільки через SABR;
- `IOS` (20.47.4) і `ANDROID_VR` (1.62.27) — резервні, віддають прямі URL для
  всіх adaptive-форматів (перевірено живими запитами);
- `WEB` (2.20261201.01.00) — панель опису з «Made with AI» через
  `X-Goog-FieldMask` (відповідь ~0.7 КБ).

## Виправлені баги

- Заголовок `X-Goog-Api-Format-Version: 2` був оголошений, але не надсилався.
  Тепер надсилається і приймається сервером.
- `visitorData` не зберігався. Тепер читається з `responseContext.visitorData`,
  зберігається в `VisitorStore` і надсилається в `X-Goog-Visitor-Id` і
  `context.client.visitorData`.
- Текст HTTP-помилки губився. Тепер читається тіло помилки; `InnerTubeException`
  містить код і повідомлення сервера (напр. `Precondition check failed.`).
- Не було повторів і запасного хоста. Тепер 3 спроби з паузою і хост
  `youtubei.googleapis.com` як другий.
- `next` повертав ~1.7 МБ. З `X-Goog-FieldMask` сторінка перегляду важить
  ~20–170 КБ (залежить від відео), а запит токена коментарів — ~0.4 КБ.
- `get_transcript` для ANDROID повертає HTTP 400 `Precondition check failed.`.
  Тому транскрипт береться з `captions.playerCaptionsTracklistRenderer.captionTracks[].baseUrl`.
- Канал у `next` приходив не завжди: у двох макетах поля різні
  (`attributedTitle` і `title`). Тепер читаються обидва, плюс `channelId`.
- Додано таймаути, ліміт спроб, паузу між спробами, `utcOffsetMinutes`,
  кеш LRU і збереження `visitorData` між запусками через `VisitorStore`.

## Використання (Java)

```java
SmartTubeCore core = new SmartTubeCore(DeviceProfile.samsungS22Ultra(), "uk", "UA");

PlayerInfo player = core.getPlayer("dQw4w9WgXcQ");
VideoFormat video = player.bestVideo(1080);   // прямий URL, 1080p
VideoFormat audio = player.bestAudio();       // прямий URL, аудіо
VideoFormat progressive = player.bestProgressive(720); // 360p зі звуком

WatchInfo watch = core.getWatch("ubI47E4roVs");
boolean madeWithAi = watch.aiBadge;            // чип "AI" біля назви

AiDisclosure ai = core.getAiDisclosure("ubI47E4roVs");
if (ai.isMadeWithAi()) {
    String header = ai.header;                 // "Made with AI"
    String link = ai.learnMoreUrl;             // .../answer/15447836
}

// Веб-версія: значок AI (metadataBadgeRenderer) і підпис «Made with AI» за один запит
WebInfo web = core.getWebInfo("idiOwHh3pwM");
boolean webAiBadge = web.hasAiBadge();         // true для idiOwHh3pwM
String webHeader = web.aiDisclosure.header;    // "Made with AI"
WatchInfo webWatch = core.getWatchWeb("idiOwHh3pwM");

List<TranscriptSegment> lines = core.getTranscript("dQw4w9WgXcQ", "en");
List<SearchItem> results = core.search("cats");
CommentsPage comments = core.getComments("dQw4w9WgXcQ");
if (comments.hasMore()) {
    CommentsPage next = core.getCommentsPage(comments.continuation);
}
```

Свій `VisitorStore` (наприклад, поверх `SharedPreferences`) можна передати в
конструктор `SmartTubeCore(profile, language, country, store)`.

## Збірка

`api-android/build.gradle` — звичайна Android-бібліотека (Java 8, без залежностей).
Щоб підключити до застосунку, додати в `settings.gradle`:

```groovy
include ':smarttubef-api'
project(':smarttubef-api').projectDir = new File(rootDir, '../youtubeapiandroid/api-android')
```

і в `build.gradle` застосунку: `implementation project(':smarttubef-api')`.

Швидка перевірка компіляції без Gradle:

```bash
javac -source 8 -target 8 -cp <android.jar> -d /tmp/classes $(find api-android/src/main/java -name "*.java")
```

## Перевірка API

```bash
python tools/verify_core_api.py        # усі функції ядра через curl
python tools/verify_android_api.py dQw4w9WgXcQ
python tools/probe_api.py next ubI47E4roVs --web
```

`verify_core_api.py` робить живі запити через `curl` і друкує PASS/FAIL для
кожного пункту: ANDROID player, SABR, visitorData, другий хост, field mask,
значок AI, резервні клієнти IOS/ANDROID_VR, панель «Made with AI», субтитри,
пошук, коментарі (2 сторінки), `resolve_url`, `updated_metadata`, текст помилки.

## Інтеграція в застосунок SmartTubeF

Модуль `:smarttubef-api` підключено в `fork/SmartTubeF/settings.gradle`, залежність
додано в `common/build.gradle`. Мост між застосунком і ядром —
`com.eds.smarttubef.common.misc.ApiCoreManager`:

- будує `SmartTubeCore` з даних пристрою, мови застосунку та налаштувань `ApiData`;
- зберігає `visitorData` у `SharedPreferences` (`smarttubef_api`);
- застосовує таймаут, кількість спроб, запасний хост (`setHostFallbackEnabled`),
  кеш і резервні клієнти для прямих URL;
- у фоновому потоці завантажує опис відео та підпис «Made with AI» для вікна
  інформації про відео.

Нові налаштування: **Налаштування → API SmartTubeF** (`ApiSettingsPresenter`,
`ApiData`): увімкнення ядра, прямі URL, позначка ШІ, запасний хост, таймаут,
спроби, кеш і перевірка з’єднання.

Виправлення в ядрі: `PlayerInfo.parse(..., fallbackVideoId)` тепер заповнює
`videoId` з відомого id, якщо відповідь YouTube його не містить.
