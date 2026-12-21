package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.security.MessageDigest;
import java.util.Iterator;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * Small InnerTube client that sends the same data as the official YouTube for Android app.
 *
 * <p>Stability features added in the 21.49 fork:</p>
 * <ul>
 *   <li>retries with backoff and a second host (youtubei.googleapis.com) when the main host fails;</li>
 *   <li>HTTP error body is read, so the server message is in {@link InnerTubeException};</li>
 *   <li>visitorData from responseContext is saved and sent back in later requests;</li>
 *   <li>the format version header (X-Goog-Api-Format-Version: 2) is sent; the old code forgot it;</li>
 *   <li>optional X-Goog-FieldMask cuts a watch next answer from ~1.7 MB to ~20 KB;</li>
 *   <li>configurable timeouts, UTC offset and visitor storage.</li>
 * </ul>
 *
 * <p>Note: since version 21.x the ANDROID client answers with SABR formats only.
 * The adaptive formats have no direct URL; only the 360p progressive format does.
 * Use {@link ClientType#IOS} or {@link ClientType#ANDROID_VR}, or {@link SmartTubeCore},
 * when you need plain DASH/HLS URLs.</p>
 */
public class InnerTubeClient {
    public static final int DEFAULT_TIMEOUT_MS = 20000;
    public static final int DEFAULT_MAX_ATTEMPTS = 3;
    public static final long DEFAULT_RETRY_DELAY_MS = 350L;

    private static final String[] HOSTS = AndroidClient.hosts();

    private final ClientType clientType;
    private final DeviceProfile profile;
    private final String language;
    private final String country;
    private VisitorStore visitorStore;
    private String visitorId;
    private int utcOffsetMinutes = 0;
    private int timeoutMs = DEFAULT_TIMEOUT_MS;
    private int maxAttempts = DEFAULT_MAX_ATTEMPTS;
    private long retryDelayMs = DEFAULT_RETRY_DELAY_MS;
    private boolean hostFallbackEnabled = true;

    // Optional authentication for write endpoints (comments, likes, ...).
    // When set, the client sends the Cookie and Authorization headers.
    private String cookieString;
    private String sapisid;

    public InnerTubeClient(DeviceProfile profile, String language, String country) {
        this(ClientType.ANDROID, profile, language, country, new VisitorStore.Memory());
    }

    public InnerTubeClient(ClientType clientType, DeviceProfile profile, String language, String country) {
        this(clientType, profile, language, country, new VisitorStore.Memory());
    }

    public InnerTubeClient(ClientType clientType, DeviceProfile profile, String language, String country,
                           VisitorStore visitorStore) {
        this.clientType = clientType == null ? ClientType.ANDROID : clientType;
        this.profile = profile == null ? DeviceProfile.samsungS22Ultra() : profile;
        this.language = language == null || language.length() == 0 ? "en" : language;
        this.country = country == null || country.length() == 0 ? "US" : country;
        this.visitorStore = visitorStore;
        if (visitorStore != null) {
            this.visitorId = normalizeVisitorData(visitorStore.load());
        }
    }

    public ClientType getClientType() {
        return clientType;
    }

    public String getVisitorId() {
        return visitorId;
    }

    public void setVisitorId(String visitorId) {
        this.visitorId = normalizeVisitorData(visitorId);
        if (visitorStore != null && this.visitorId != null) {
            visitorStore.save(this.visitorId);
        }
    }

    public InnerTubeClient setVisitorStore(VisitorStore visitorStore) {
        this.visitorStore = visitorStore;
        if (visitorStore != null) {
            String saved = visitorStore.load();
            if (saved != null && saved.length() > 0) {
                this.visitorId = normalizeVisitorData(saved);
            }
        }
        return this;
    }

    public InnerTubeClient setUtcOffsetMinutes(int utcOffsetMinutes) {
        this.utcOffsetMinutes = utcOffsetMinutes;
        return this;
    }

    public InnerTubeClient setTimeoutMs(int timeoutMs) {
        if (timeoutMs > 0) {
            this.timeoutMs = timeoutMs;
        }
        return this;
    }

    public InnerTubeClient setMaxAttempts(int maxAttempts) {
        if (maxAttempts > 0) {
            this.maxAttempts = maxAttempts;
        }
        return this;
    }

    public InnerTubeClient setRetryDelayMs(long retryDelayMs) {
        if (retryDelayMs >= 0) {
            this.retryDelayMs = retryDelayMs;
        }
        return this;
    }

    /** When false, all attempts use the main host; the second host is skipped. */
    public InnerTubeClient setHostFallbackEnabled(boolean enabled) {
        this.hostFallbackEnabled = enabled;
        return this;
    }

    /** Sets the raw Cookie header value used for authenticated requests. */
    public InnerTubeClient setCookieString(String cookieString) {
        this.cookieString = cookieString;
        return this;
    }

    /** Sets the SAPISID value used to build the SAPISIDHASH Authorization header. */
    public InnerTubeClient setSapisid(String sapisid) {
        this.sapisid = sapisid;
        return this;
    }

    public String getCookieString() {
        return cookieString;
    }

    public String getSapisid() {
        return sapisid;
    }

    public boolean isHostFallbackEnabled() {
        return hostFallbackEnabled;
    }

    /** POST /youtubei/v1/player */
    public JSONObject player(String videoId) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("videoId", videoId);
        body.put("contentCheckOk", true);
        body.put("racyCheckOk", true);

        JSONObject contentPlaybackContext = new JSONObject();
        contentPlaybackContext.put("html5Preference", "HTML5_PREF_WANTS");
        JSONObject playbackContext = new JSONObject();
        playbackContext.put("contentPlaybackContext", contentPlaybackContext);
        body.put("playbackContext", playbackContext);

        return post("player", body);
    }

    /** POST /youtubei/v1/next */
    public JSONObject next(String videoId) throws IOException, JSONException {
        return next(videoId, null);
    }

    /** POST /youtubei/v1/next with an optional params token. */
    public JSONObject next(String videoId, String params) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("videoId", videoId);
        if (params != null && params.length() > 0) {
            body.put("params", params);
        }
        return post("next", body);
    }

    /** POST /youtubei/v1/next and ask only for the fields in the mask. */
    public JSONObject nextWithMask(String videoId, String fieldMask) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("videoId", videoId);
        return post("next", body, fieldMask);
    }

    /** POST /youtubei/v1/next with a continuation token (comments, next pages). */
    public JSONObject nextContinuation(String continuation) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("continuation", continuation);
        return post("next", body);
    }

    /** POST /youtubei/v1/browse */
    public JSONObject browse(String browseId) throws IOException, JSONException {
        return browse(browseId, null);
    }

    /** POST /youtubei/v1/browse with an optional params token. */
    public JSONObject browse(String browseId, String params) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("browseId", browseId);
        if (params != null && params.length() > 0) {
            body.put("params", params);
        }
        return post("browse", body);
    }

    /** POST /youtubei/v1/search */
    public JSONObject search(String query) throws IOException, JSONException {
        return search(query, null);
    }

    /** POST /youtubei/v1/search with optional params. */
    public JSONObject search(String query, String params) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("query", query);
        if (params != null && params.length() > 0) {
            body.put("params", params);
        }
        return post("search", body);
    }

    /** POST /youtubei/v1/guide */
    public JSONObject guide() throws IOException, JSONException {
        return post("guide", baseBody());
    }

    /** POST /youtubei/v1/navigation/resolve_url */
    public JSONObject resolveUrl(String url) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("url", url);
        return post("navigation/resolve_url", body);
    }

    /** POST /youtubei/v1/updated_metadata */
    public JSONObject updatedMetadata(String videoId) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("videoId", videoId);
        return post("updated_metadata", body);
    }

    /** POST /youtubei/v1/get_transcript with a prepared params token. */
    public JSONObject getTranscript(String params) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("params", params);
        return post("get_transcript", body);
    }

    /** POST /youtubei/v1/visitor_id and stores the returned visitorData. */
    public String refreshVisitorId() throws IOException, JSONException {
        JSONObject response = post("visitor_id", baseBody());
        String token = normalizeVisitorData(Json.str(response, "responseContext", "visitorData"));
        if (token != null && token.length() > 0) {
            setVisitorId(token);
        }
        return visitorId;
    }

    /** Sends one request and returns the parsed answer. */
    public JSONObject post(String method, JSONObject body) throws IOException, JSONException {
        return post(method, body, null);
    }

    /** Sends one request with an optional X-Goog-FieldMask header. */
    public JSONObject post(String method, JSONObject body, String fieldMask) throws IOException, JSONException {
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        int attempts = Math.max(1, maxAttempts);
        IOException lastError = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            String host = HOSTS[hostFallbackEnabled ? (attempt - 1) % HOSTS.length : 0];
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(AndroidClient.endpoint(host, method)).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(timeoutMs);
                connection.setReadTimeout(timeoutMs);
                connection.setDoOutput(true);
                connection.setUseCaches(false);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setRequestProperty("Accept-Encoding", "gzip");
                connection.setRequestProperty(AndroidClient.HEADER_USER_AGENT, userAgent());
                if (clientType.sendsAndroidHeaders) {
                    connection.setRequestProperty(AndroidClient.HEADER_CLIENT_NAME,
                            String.valueOf(AndroidClient.CLIENT_ID));
                    connection.setRequestProperty(AndroidClient.HEADER_CLIENT_VERSION,
                            AndroidClient.CLIENT_VERSION);
                    connection.setRequestProperty(AndroidClient.HEADER_FORMAT_VERSION,
                            AndroidClient.API_FORMAT_VERSION);
                }
                if (fieldMask != null && fieldMask.length() > 0) {
                    connection.setRequestProperty(AndroidClient.HEADER_FIELD_MASK, fieldMask);
                }
                if (visitorId != null && visitorId.length() > 0) {
                    connection.setRequestProperty(AndroidClient.HEADER_VISITOR_ID, visitorId);
                }
                if (clientType == ClientType.WEB) {
                    connection.setRequestProperty(AndroidClient.HEADER_CLIENT_NAME, "1");
                }
                if (cookieString != null && cookieString.length() > 0) {
                    connection.setRequestProperty("Cookie", cookieString);
                }
                String authHeader = sapisidHash();
                if (authHeader != null) {
                    connection.setRequestProperty("Authorization", authHeader);
                    connection.setRequestProperty("Origin", "https://www.youtube.com");
                }

                OutputStream out = connection.getOutputStream();
                try {
                    out.write(payload);
                } finally {
                    out.close();
                }

                int code = connection.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw InnerTubeException.fromHttp(method, code, readError(connection));
                }

                InputStream in = connection.getInputStream();
                String text;
                try {
                    if (isGzip(connection.getContentEncoding())) {
                        in = new GZIPInputStream(in);
                    }
                    text = readText(in);
                } finally {
                    in.close();
                }
                JSONObject json = new JSONObject(text);
                captureVisitorId(json);
                return json;
            } catch (IOException e) {
                boolean retryable = !(e instanceof InnerTubeException)
                        || ((InnerTubeException) e).retryable;
                lastError = e;
                if (!retryable || attempt == attempts) {
                    throw e;
                }
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
            sleepBeforeRetry(attempt);
        }
        throw lastError != null ? lastError : new IOException("InnerTube " + method + " failed");
    }

    /** GET text from a URL, for example a caption track. Handles gzip and retries. */
    public String getText(String url) throws IOException {
        int attempts = Math.max(1, maxAttempts);
        IOException lastError = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(timeoutMs);
                connection.setReadTimeout(timeoutMs);
                connection.setUseCaches(false);
                connection.setRequestProperty(AndroidClient.HEADER_USER_AGENT, userAgent());
                connection.setRequestProperty("Accept-Encoding", "gzip");
                int code = connection.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new InnerTubeException("GET", code, "GET failed: HTTP " + code,
                            code == 429 || code >= 500);
                }
                InputStream in = connection.getInputStream();
                try {
                    if (isGzip(connection.getContentEncoding())) {
                        in = new GZIPInputStream(in);
                    }
                    return readText(in);
                } finally {
                    in.close();
                }
            } catch (IOException e) {
                boolean retryable = !(e instanceof InnerTubeException)
                        || ((InnerTubeException) e).retryable;
                lastError = e;
                if (!retryable || attempt == attempts) {
                    throw e;
                }
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
            sleepBeforeRetry(attempt);
        }
        throw lastError != null ? lastError : new IOException("GET failed");
    }

    /** Computes the SAPISIDHASH Authorization header, or null when no SAPISID is set. */
    private String sapisidHash() {
        if (sapisid == null || sapisid.length() == 0) {
            return null;
        }
        long timestamp = System.currentTimeMillis() / 1000L;
        String input = timestamp + " " + sapisid + " https://www.youtube.com";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return "SAPISIDHASH " + timestamp + "_" + hex.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** Extracts the comments-section continuation token from a /next answer. */
    public String getCommentsContinuationToken(String videoId) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("videoId", videoId);
        JSONObject response = post("next", body);
        return findContinuationToken(response);
    }

    /** Loads the comments section and returns the createCommentParams token. */
    public String getCreateCommentParams(String continuationToken) throws IOException, JSONException {
        if (continuationToken == null || continuationToken.length() == 0) {
            return null;
        }
        JSONObject body = baseBody();
        body.put("continuation", continuationToken);
        JSONObject response = post("next", body);
        return findString(response, "createCommentParams");
    }

    /** Posts a top-level comment on a video. Requires authentication. */
    public JSONObject createComment(String videoId, String text) throws IOException, JSONException {
        String cont = getCommentsContinuationToken(videoId);
        if (cont == null) {
            throw new IOException("no comments continuation token for " + videoId);
        }
        String params = getCreateCommentParams(cont);
        if (params == null) {
            throw new IOException("no createCommentParams for " + videoId);
        }
        JSONObject body = baseBody();
        body.put("commentText", text == null ? "" : text);
        body.put("createCommentParams", params);
        return post("comment/create_comment", body);
    }

    /** Posts a reply to an existing comment. Requires createReplyParams from the comment. */
    public JSONObject createCommentReply(String createReplyParams, String text) throws IOException, JSONException {
        JSONObject body = baseBody();
        body.put("commentText", text == null ? "" : text);
        body.put("createReplyParams", createReplyParams);
        return post("comment/create_comment_reply", body);
    }

    /** Sends a message to a live chat. params comes from the chat input box (get_live_chat). */
    public JSONObject sendLiveChatMessage(String params, String text, String clientMessageId)
            throws IOException, JSONException {
        JSONObject richMessage = new JSONObject();
        JSONArray textSegments = new JSONArray();
        JSONObject segment = new JSONObject();
        segment.put("text", text == null ? "" : text);
        textSegments.put(segment);
        richMessage.put("textSegments", textSegments);

        JSONObject body = baseBody();
        body.put("params", params);
        body.put("clientMessageId", clientMessageId == null ? "" : clientMessageId);
        body.put("richMessage", richMessage);
        return post("live_chat/send_message", body);
    }

    private static String findContinuationToken(Object node) {
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            if (object.has("continuationItemRenderer")) {
                JSONObject cir = object.optJSONObject("continuationItemRenderer");
                if (cir != null) {
                    JSONObject ce = cir.optJSONObject("continuationEndpoint");
                    if (ce != null) {
                        JSONObject cc = ce.optJSONObject("continuationCommand");
                        if (cc != null) {
                            String token = cc.optString("token", null);
                            if (token != null && token.length() > 0) {
                                return token;
                            }
                        }
                    }
                }
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String found = findContinuationToken(object.opt(keys.next()));
                if (found != null) {
                    return found;
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                String found = findContinuationToken(array.opt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static String findString(Object node, String key) {
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            if (object.has(key)) {
                Object value = object.opt(key);
                if (value instanceof String) {
                    return (String) value;
                }
            }
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String found = findString(object.opt(keys.next()), key);
                if (found != null) {
                    return found;
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                String found = findString(array.opt(i), key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /** Builds the context block: client data, user data and the visitor id. */
    protected JSONObject baseBody() throws JSONException {
        JSONObject client = new JSONObject();
        clientType.fillClient(client, profile, language, country, utcOffsetMinutes);
        if (visitorId != null && visitorId.length() > 0) {
            client.put("visitorData", visitorId);
        }

        JSONObject user = new JSONObject();
        user.put("enableSafetyMode", false);
        user.put("lockedSafetyMode", false);

        JSONObject context = new JSONObject();
        context.put("client", client);
        context.put("user", user);

        JSONObject body = new JSONObject();
        body.put("context", context);
        return body;
    }

    private String userAgent() {
        return clientType.userAgent(profile, language + "_" + country);
    }

    private void captureVisitorId(JSONObject response) {
        String token = normalizeVisitorData(Json.str(response, "responseContext", "visitorData"));
        if (token != null && token.length() > 0 && !token.equals(visitorId)) {
            visitorId = token;
            if (visitorStore != null) {
                visitorStore.save(token);
            }
        }
    }

    private static String normalizeVisitorData(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("%3D", "=").replace("%3d", "=")
                .replace("%2F", "/").replace("%2f", "/")
                .replace("%2B", "+").replace("%2b", "+");
    }

    private void sleepBeforeRetry(int attempt) throws IOException {
        if (retryDelayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(retryDelayMs * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during retry", e);
        }
    }

    private static String readError(HttpURLConnection connection) {
        InputStream errorStream = null;
        try {
            errorStream = connection.getErrorStream();
            if (errorStream == null) {
                return "";
            }
            if (isGzip(connection.getContentEncoding())) {
                try {
                    errorStream = new GZIPInputStream(errorStream);
                } catch (IOException ignored) {
                    // Error body is usually plain text. Read it as is.
                }
            }
            return readText(errorStream);
        } catch (IOException e) {
            return "";
        } finally {
            if (errorStream != null) {
                try {
                    errorStream.close();
                } catch (IOException ignored) {
                    // Nothing to do.
                }
            }
        }
    }

    private static boolean isGzip(String contentEncoding) {
        return contentEncoding != null && contentEncoding.toLowerCase().contains("gzip");
    }

    private static String readText(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while ((read = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}
