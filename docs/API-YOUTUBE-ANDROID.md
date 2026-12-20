# YouTube API: розбір офіційного APK 21.49.128

Дослідження APK `youtube-21-49-128.apk` і приватного API InnerTube.
Дата: 14.12.2026.

> Повний огляд API, включно з новим шаром Elements і значком «Made with AI»,
> є в [API-FULL.md](API-FULL.md).

## 1. Що це за APK

| Поле | Значення |
|---|---|
| Пакет | `com.google.android.youtube` |
| Версія | `21.49.128` (versionCode 1561319616) |
| minSdk | 29 (Android 10) |
| targetSdk | 37 (Android 17, DEV) |
| Розмір | 218 МБ, 16 969 файлів, 8 dex |

Застосунок не використовує публічний YouTube Data API v3. Він працює з приватним API InnerTube.

## 2. Мережевий рівень

### Хости

Знайдені в dex рядки:

- `https://youtubei.googleapis.com`
- `https://www.youtube.com/youtubei/v1` (база шляху `youtubei/v1`)
- sandbox: `green-`, `release-`, `test-youtubei.sandbox.googleapis.com`
- `https://upload.youtube.com/upload/youtubei` (завантаження)

### Заголовки

| Заголовок | Значення |
|---|---|
| `X-Youtube-Client-Name` | `3` (ANDROID) |
| `X-Youtube-Client-Version` | `21.49.128` |
| `X-GOOG-API-FORMAT-VERSION` | `2` (у застосунку) |
| `X-Goog-Visitor-Id` | visitor data |
| `User-Agent` | `com.google.android.youtube/21.49.128 (...)` |

### Ключ API

`AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w` — ключ застосунку Android.
У dex є ще 7 ключів для інших сервісів Google (Cast, Kids, Music тощо).

### Тіло запиту

Офіційний застосунок надсилає **protobuf** (`application/x-protobuf`,
`youtube.api.pfiinnertube.YoutubeApiInnertube`). Класи контексту:
`InnertubeContext$ClientInfo`, `InnertubeContext$InnerTubeContext`.

Для форку обрано JSON: він приймається тим самим endpoint і дає той самий результат.
Перевірено запитом до `/player` — статус `OK`.

## 3. Контекст клієнта ANDROID

Поля, які надсилає застосунок (перевірено живим запитом):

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

Формат User-Agent (рядки `(Linux; U; Android `, ` Build/`, `; gzip` у dex):

```
com.google.android.youtube/<версія> (Linux; U; Android <release>; <мова_країна>; <модель> Build/<buildId>) gzip
```

## 4. Головний висновок: тільки SABR

Живий запит `POST /youtubei/v1/player` з даними ANDROID 21.49.128:

- HTTP 200, статус `OK`;
- 1 progressive формат (360p, має прямий `url`) і 29 adaptive форматів;
- **жоден adaptive формат не має прямого `url`**;
- у відповіді є `streamingData.serverAbrStreamingUrl` (SABR);
- є блок `attestation.playerAttestationRenderer.challenge`.

Отже, офіційний Android-клієнт більше не віддає прямі DASH-посилання.
Форк мусить грати через SABR (ustreamer) або брати URL з іншого клієнта
(`TV`, `WEB_EMBEDDED_PLAYER`, `VISIONOS`).

## 5. SABR / Ustreamer

Знайдені класи та рядки:

- `MediaCommonConfigOuterClass$MediaUstreamerRequestConfig`
- `PLATYPUS_*` (рушій відтворення), `PlatypusOnesie`
- `SabrSeekOuterClass$SabrSeek`, `SabrLiveProtos$SabrLiveMetadata`
- телеметрія: `sabr.reloadloop`, `sabr.mismatch`, `sabr.badpartialsegment`

Шаблон конфігурації Ustreamer з dex (порядок полів):

```
xwrapper;platypusOnlineCache;platypusOfflineCache;bufferManager;videoId;poToken;tokenManager;watchEndpointUstreamerConfig
```

Тобто SABR-запит прив'язаний до `videoId` і `poToken`.

## 6. PoToken і атестація

- `com.google.android.gms.potokens.internal.IPoTokensService` — сервіс Play Services для PoToken;
- `DroidGuard` (`com.google.ccc.abuse.droidguard.DroidGuard`) — генерація токена на пристрої;
- `PoTokens.API`, `OnPoTokenMintedCallback`, `xwrapper;...;poToken`;
- `AttestationClient`, `KeyAttestationManager`, `RealTimeAttestation`,
  `Request failed for attestation challenge`.

Для запиту `/player` PoToken не знадобився. Для потоку SABR/GVS токен потрібен,
і його неможливо отримати без Play Services і DroidGuard. Це головне обмеження
для сторонніх клієнтів.

## 7. Що зроблено у форку

```
api-android/src/main/java/com/eds/smarttubef/api/android/
    AndroidClient.java     константи: пакет, версія, ключ, хости, заголовки, UA
    DeviceProfile.java     дані пристрою (Samsung S22 Ultra, Android 11, API 30)
    InnerTubeClient.java   запити player/browse/next/search (JSON)
tools/verify_android_api.py   перевірка API живим запитом
```

`InnerTubeClient` повторює контекст, ключ, заголовки та User-Agent застосунку.
Тіло — JSON, не protobuf.

## 8. План далі (виконано в `SmartTubeCore`)

1. Парсер `player` — `PlayerInfo` (videoDetails, captions, formats, SABR, атестація).
2. Прямі URL без SABR — резервні клієнти `IOS` і `ANDROID_VR` у `SmartTubeCore.getPlayer`.
3. `visitorData` і `X-Goog-Visitor-Id` — зберігаються в `VisitorStore` і надсилаються.
4. Панель опису «Made with AI» — `getAiDisclosure` через `WEB` з field mask.
5. Субтитри — `getTranscript` через `captionTracks[].baseUrl`.
6. Ще лишилось: вхід в акаунт (OAuth, TV-клієнт) і SABR-клієнт з PoToken.
7. Веб-версія: `getWebInfo`/`getWatchWeb` читають веб-`metadataBadgeRenderer`
   (значок AI) і блок «Made with AI» одним WEB-запитом (розділ 13 в API-FULL.md).

Деталі — у [API-FULL.md](API-FULL.md), розділи 12 і 13.
