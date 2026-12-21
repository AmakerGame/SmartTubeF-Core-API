package com.eds.smarttubef.api.android;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Entry point of the SmartTubeF API core.
 *
 * <p>One call gives ready data for the player and the TV screens:</p>
 * <ul>
 *   <li>{@link #getPlayer(String)} — formats with direct URLs. The ANDROID 21.49.128 client
 *       answers with SABR only, so the core falls back to IOS and ANDROID_VR (verified live);</li>
 *   <li>{@link #getWatch(String)} — title, channel, views, badges and the AI chip from a small
 *       field-masked next answer;</li>
 *   <li>{@link #getAiDisclosure(String)} — the "Made with AI" block with its help link;</li>
 *   <li>{@link #getTranscript(String, String)} — caption lines from a caption track URL;</li>
 *   <li>{@link #search(String)} — video rows from search;</li>
 *   <li>{@link #getComments(String)} — first page of comments (use the token for more);</li>
 *   <li>{@link #resolveUrl(String)} — video, playlist, channel or search from a link.</li>
 * </ul>
 *
 * <p>Parsed results are cached for {@code cacheTtlMs} to save requests and to keep the UI stable
 * on slow networks. Every client call has retries and a host fallback; see {@link InnerTubeClient}.</p>
 */
public class SmartTubeCore {
    private static final String WATCH_MASK =
            "contents.singleColumnWatchNextResults.results.results.contents.slimVideoMetadataSectionRenderer";
    private static final String AI_DISCLOSURE_MASK =
            "engagementPanels.engagementPanelSectionListRenderer.content."
                    + "structuredDescriptionContentRenderer.items.howThisWasMadeSectionViewModel";
    private static final String WEB_INFO_MASK =
            "contents.twoColumnWatchNextResults.results.results.contents.videoPrimaryInfoRenderer,"
                    + "contents.twoColumnWatchNextResults.results.results.contents."
                    + "videoSecondaryInfoRenderer.owner.videoOwnerRenderer.title,"
                    + "contents.twoColumnWatchNextResults.results.results.contents."
                    + "videoSecondaryInfoRenderer.owner.videoOwnerRenderer."
                    + "navigationEndpoint.browseEndpoint.browseId,"
                    + AI_DISCLOSURE_MASK;
    private static final String COMMENT_MASK =
            "engagementPanels.engagementPanelSectionListRenderer.panelIdentifier,"
                    + "engagementPanels.engagementPanelSectionListRenderer.content.sectionListRenderer.continuations";

    private final DeviceProfile profile;
    private final String language;
    private final String country;
    private final InnerTubeClient android;
    private final InnerTubeClient ios;
    private final InnerTubeClient androidVr;
    private final InnerTubeClient web;
    private final ResponseCache cache;
    private final boolean preferDirectUrls;

    public SmartTubeCore() {
        this(DeviceProfile.samsungS22Ultra(), "en", "US");
    }

    public SmartTubeCore(DeviceProfile profile, String language, String country) {
        this(profile, language, country, new VisitorStore.Memory(), true, 300000L);
    }

    public SmartTubeCore(DeviceProfile profile, String language, String country, VisitorStore visitorStore) {
        this(profile, language, country, visitorStore, true, 300000L);
    }

    public SmartTubeCore(DeviceProfile profile, String language, String country, VisitorStore visitorStore,
                         boolean preferDirectUrls, long cacheTtlMs) {
        this.profile = profile == null ? DeviceProfile.samsungS22Ultra() : profile;
        this.language = language == null || language.length() == 0 ? "en" : language;
        this.country = country == null || country.length() == 0 ? "US" : country;
        this.preferDirectUrls = preferDirectUrls;
        this.android = new InnerTubeClient(ClientType.ANDROID, this.profile, this.language, this.country,
                visitorStore);
        this.ios = new InnerTubeClient(ClientType.IOS, this.profile, this.language, this.country, visitorStore);
        this.androidVr = new InnerTubeClient(ClientType.ANDROID_VR, this.profile, this.language, this.country,
                visitorStore);
        this.web = new InnerTubeClient(ClientType.WEB, this.profile, this.language, this.country, visitorStore);
        this.cache = new ResponseCache(64, cacheTtlMs);
    }

    public DeviceProfile getProfile() {
        return profile;
    }

    public InnerTubeClient getAndroidClient() {
        return android;
    }

    public InnerTubeClient getClient(ClientType type) {
        switch (type) {
            case IOS:
                return ios;
            case ANDROID_VR:
                return androidVr;
            case WEB:
                return web;
            case ANDROID:
            default:
                return android;
        }
    }

    public void clearCache() {
        cache.clear();
    }

    /**
     * Player data with direct URLs when possible. Tries IOS and ANDROID_VR when the
     * ANDROID answer has SABR only.
     */
    public PlayerInfo getPlayer(String videoId) throws IOException, JSONException {
        String key = "player:" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof PlayerInfo) {
            return (PlayerInfo) cached;
        }
        PlayerInfo info = PlayerInfo.parse(android.player(videoId), ClientType.ANDROID.name(), videoId);
        if (preferDirectUrls && info.isPlayable() && !info.hasDirectUrls()) {
            ClientType[] fallbacks = {ClientType.IOS, ClientType.ANDROID_VR};
            for (ClientType type : fallbacks) {
                try {
                    PlayerInfo candidate = PlayerInfo.parse(getClient(type).player(videoId), type.name(), videoId);
                    if (candidate.isPlayable() && candidate.hasDirectUrls()) {
                        // Keep the ANDROID metadata and captions, take formats from the fallback.
                        info = new PlayerInfo(
                                info.videoId, info.title, info.author, info.channelId, info.description,
                                info.lengthSeconds, info.viewCount, info.liveContent, info.playabilityStatus,
                                info.playabilityReason,
                                candidate.formats.isEmpty() ? info.formats : candidate.formats,
                                candidate.adaptiveFormats,
                                info.captions.isEmpty() ? candidate.captions : info.captions,
                                candidate.sabrUrl, info.hasAttestation, candidate.sourceClient);
                        break;
                    }
                } catch (IOException | JSONException ignored) {
                    // Try the next fallback client. Keep the ANDROID answer if all fail.
                }
            }
        }
        cache.put(key, info);
        return info;
    }

    /** Player data from one chosen client, with no fallback. */
    public PlayerInfo getPlayer(String videoId, ClientType type) throws IOException, JSONException {
        String key = "player:" + type.name() + ":" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof PlayerInfo) {
            return (PlayerInfo) cached;
        }
        PlayerInfo info = PlayerInfo.parse(getClient(type).player(videoId), type.name(), videoId);
        cache.put(key, info);
        return info;
    }

    /** Watch page metadata: title, channel, views, badges and the AI chip. */
    public WatchInfo getWatch(String videoId) throws IOException, JSONException {
        String key = "watch:" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof WatchInfo) {
            return (WatchInfo) cached;
        }
        WatchInfo info = WatchInfo.parse(android.nextWithMask(videoId, WATCH_MASK), videoId);
        if (info.title == null || info.title.length() == 0) {
            info = WatchInfo.parse(android.next(videoId), videoId);
        }
        cache.put(key, info);
        return info;
    }

    /**
     * Web client watch data: title, views, channel, badges (including the web
     * "AI" badge) and the "Made with AI" disclosure from one field-masked next.
     */
    public WebInfo getWebInfo(String videoId) throws IOException, JSONException {
        String key = "web:" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof WebInfo) {
            return (WebInfo) cached;
        }
        JSONObject raw = web.nextWithMask(videoId, WEB_INFO_MASK);
        WebInfo info = new WebInfo(WatchInfo.parse(raw, videoId), AiDisclosure.parse(raw));
        cache.put(key, info);
        cache.put("ai:" + videoId, info.aiDisclosure);
        cache.put("watchweb:" + videoId, info.watch);
        return info;
    }

    /** Watch metadata from the WEB client (its own renderers and badges). */
    public WatchInfo getWatchWeb(String videoId) throws IOException, JSONException {
        return getWebInfo(videoId).watch;
    }

    /** "Made with AI" disclosure from the description panel. */
    public AiDisclosure getAiDisclosure(String videoId) throws IOException, JSONException {
        String key = "ai:" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof AiDisclosure) {
            return (AiDisclosure) cached;
        }
        JSONObject raw = web.nextWithMask(videoId, AI_DISCLOSURE_MASK);
        AiDisclosure disclosure = AiDisclosure.parse(raw);
        cache.put(key, disclosure);
        return disclosure;
    }

    /** Caption lines of the best track for the language, or an empty list when there is no track. */
    public List<TranscriptSegment> getTranscript(String videoId) throws IOException, JSONException {
        return getTranscript(videoId, null);
    }

    /** Caption lines for a language code like "en"; null picks a manual track, then any track. */
    @SuppressWarnings("unchecked")
    public List<TranscriptSegment> getTranscript(String videoId, String languageCode)
            throws IOException, JSONException {
        String key = "transcript:" + videoId + ":" + (languageCode == null ? "" : languageCode);
        Object cached = cache.get(key);
        if (cached instanceof List) {
            return (List<TranscriptSegment>) cached;
        }
        // Captions come from the ANDROID answer; fallback clients may omit them.
        PlayerInfo player = getPlayer(videoId, ClientType.ANDROID);
        CaptionTrack track = player.captionTrack(languageCode);
        if (track == null || track.baseUrl == null || track.baseUrl.length() == 0) {
            List<TranscriptSegment> empty = new ArrayList<>();
            cache.put(key, empty);
            return empty;
        }
        String body = android.getText(track.baseUrl);
        List<TranscriptSegment> segments = TranscriptParser.parse(body);
        cache.put(key, segments);
        return segments;
    }

    /** Search results (video rows). */
    @SuppressWarnings("unchecked")
    public List<SearchItem> search(String query) throws IOException, JSONException {
        String key = "search:" + query;
        Object cached = cache.get(key);
        if (cached instanceof List) {
            return (List<SearchItem>) cached;
        }
        List<SearchItem> items = SearchItem.parseList(android.search(query));
        cache.put(key, items);
        return items;
    }

    /** First page of comments for a video. */
    public CommentsPage getComments(String videoId) throws IOException, JSONException {
        String key = "comments:" + videoId;
        Object cached = cache.get(key);
        if (cached instanceof CommentsPage) {
            return (CommentsPage) cached;
        }
        JSONObject next = android.nextWithMask(videoId, COMMENT_MASK);
        String continuation = CommentsPage.findCommentContinuation(next);
        if (continuation == null) {
            CommentsPage empty = CommentsPage.empty();
            cache.put(key, empty);
            return empty;
        }
        CommentsPage page = getCommentsPage(continuation);
        cache.put(key, page);
        return page;
    }

    /** Next comments page from a continuation token. */
    public CommentsPage getCommentsPage(String continuation) throws IOException, JSONException {
        JSONObject response = android.nextContinuation(continuation);
        return CommentsPage.parse(response, continuation);
    }

    /** Resolves a YouTube link to a video, playlist, channel or search request. */
    public ResolvedUrl resolveUrl(String url) throws IOException, JSONException {
        return ResolvedUrl.parse(android.resolveUrl(url));
    }

    /** Raw browse answer (home, channel, playlist). */
    public JSONObject browse(String browseId) throws IOException, JSONException {
        return android.browse(browseId);
    }

    /** Raw guide answer (left menu). */
    public JSONObject guide() throws IOException, JSONException {
        return android.guide();
    }

    /** Raw updated_metadata answer, used during playback. */
    public JSONObject updatedMetadata(String videoId) throws IOException, JSONException {
        return android.updatedMetadata(videoId);
    }
}
