package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Parsed answer of POST /youtubei/v1/player. */
public final class PlayerInfo {
    public final String videoId;
    public final String title;
    public final String author;
    public final String channelId;
    public final String description;
    public final long lengthSeconds;
    public final long viewCount;
    public final boolean liveContent;
    public final String playabilityStatus;
    public final String playabilityReason;
    /** Progressive formats. May hold a direct URL (usually 360p). */
    public final List<VideoFormat> formats;
    /** Adaptive formats. ANDROID 21.49.128 gives SABR only; fallback clients give direct URLs. */
    public final List<VideoFormat> adaptiveFormats;
    public final List<CaptionTrack> captions;
    public final String sabrUrl;
    public final boolean hasAttestation;
    /** Client that supplied the formats: ANDROID, IOS or ANDROID_VR. */
    public final String sourceClient;

    public PlayerInfo(String videoId, String title, String author, String channelId, String description,
                      long lengthSeconds, long viewCount, boolean liveContent, String playabilityStatus,
                      String playabilityReason, List<VideoFormat> formats, List<VideoFormat> adaptiveFormats,
                      List<CaptionTrack> captions, String sabrUrl, boolean hasAttestation, String sourceClient) {
        this.videoId = videoId;
        this.title = title;
        this.author = author;
        this.channelId = channelId;
        this.description = description;
        this.lengthSeconds = lengthSeconds;
        this.viewCount = viewCount;
        this.liveContent = liveContent;
        this.playabilityStatus = playabilityStatus;
        this.playabilityReason = playabilityReason;
        this.formats = Collections.unmodifiableList(formats);
        this.adaptiveFormats = Collections.unmodifiableList(adaptiveFormats);
        this.captions = Collections.unmodifiableList(captions);
        this.sabrUrl = sabrUrl;
        this.hasAttestation = hasAttestation;
        this.sourceClient = sourceClient;
    }

    public static PlayerInfo parse(JSONObject root, String sourceClient) {
        return parse(root, sourceClient, null);
    }

    /** Parses the player answer and uses fallbackVideoId when videoDetails has no id. */
    public static PlayerInfo parse(JSONObject root, String sourceClient, String fallbackVideoId) {
        if (root == null) {
            return new PlayerInfo(fallbackVideoId, null, null, null, null, 0L, 0L, false, "ERROR", null,
                    new ArrayList<VideoFormat>(), new ArrayList<VideoFormat>(),
                    new ArrayList<CaptionTrack>(), null, false, sourceClient);
        }
        JSONObject details = root.optJSONObject("videoDetails");
        String videoId = details != null ? Json.str(details, "videoId") : null;
        if (videoId == null) {
            videoId = fallbackVideoId;
        }
        String title = details != null ? Json.str(details, "title") : null;
        String author = details != null ? Json.str(details, "author") : null;
        String channelId = details != null ? Json.str(details, "channelId") : null;
        String description = details != null ? Json.str(details, "shortDescription") : null;
        long lengthSeconds = details != null ? VideoFormat.parseLong(details.optString("lengthSeconds", "0")) : 0L;
        long viewCount = details != null ? VideoFormat.parseLong(details.optString("viewCount", "0")) : 0L;
        boolean liveContent = details != null && details.optBoolean("isLiveContent", false);

        List<VideoFormat> formats = parseFormats(root, "formats");
        List<VideoFormat> adaptive = parseFormats(root, "adaptiveFormats");

        List<CaptionTrack> captions = new ArrayList<>();
        JSONArray captionArray = Json.arr(root, "captions", "playerCaptionsTracklistRenderer", "captionTracks");
        if (captionArray != null) {
            for (int i = 0; i < captionArray.length(); i++) {
                CaptionTrack track = CaptionTrack.parse(captionArray.optJSONObject(i));
                if (track != null) {
                    captions.add(track);
                }
            }
        }

        return new PlayerInfo(
                videoId, title, author, channelId, description, lengthSeconds, viewCount, liveContent,
                Json.str(root, "playabilityStatus", "status"),
                Json.textAt(root, "playabilityStatus", "reason"),
                formats, adaptive, captions,
                Json.str(root, "streamingData", "serverAbrStreamingUrl"),
                root.has("attestation"),
                sourceClient);
    }

    private static List<VideoFormat> parseFormats(JSONObject root, String key) {
        List<VideoFormat> list = new ArrayList<>();
        JSONArray array = Json.arr(root, "streamingData", key);
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                VideoFormat format = VideoFormat.parse(array.optJSONObject(i));
                if (format != null) {
                    list.add(format);
                }
            }
        }
        return list;
    }

    public boolean isPlayable() {
        return "OK".equals(playabilityStatus);
    }

    /** True when at least one adaptive format has a direct URL (needed for DASH without SABR). */
    public boolean hasDirectUrls() {
        for (VideoFormat format : adaptiveFormats) {
            if (format.hasDirectUrl()) {
                return true;
            }
        }
        return false;
    }

    /** True when the answer has SABR but no direct adaptive URLs. */
    public boolean requiresSabr() {
        return isPlayable() && sabrUrl != null && sabrUrl.length() > 0 && !hasDirectUrls();
    }

    /** All formats with a direct URL, progressive first. */
    public List<VideoFormat> directFormats() {
        List<VideoFormat> list = new ArrayList<>();
        for (VideoFormat format : formats) {
            if (format.hasDirectUrl()) {
                list.add(format);
            }
        }
        for (VideoFormat format : adaptiveFormats) {
            if (format.hasDirectUrl()) {
                list.add(format);
            }
        }
        return list;
    }

    /** Best progressive format (video + audio) with a direct URL. */
    public VideoFormat bestProgressive(int maxHeight) {
        VideoFormat best = null;
        for (VideoFormat format : formats) {
            if (!format.hasDirectUrl() || !format.isVideo()) {
                continue;
            }
            if (maxHeight > 0 && format.height > maxHeight) {
                continue;
            }
            if (best == null || format.height > best.height
                    || (format.height == best.height && format.bitrate > best.bitrate)) {
                best = format;
            }
        }
        return best;
    }

    /** Best video-only format with a direct URL and height at or below maxHeight. */
    public VideoFormat bestVideo(int maxHeight) {
        VideoFormat best = null;
        for (VideoFormat format : allFormats()) {
            if (!format.hasDirectUrl() || !format.isVideo() || format.height <= 0) {
                continue;
            }
            if (maxHeight > 0 && format.height > maxHeight) {
                continue;
            }
            if (best == null || format.height > best.height
                    || (format.height == best.height && format.bitrate > best.bitrate)) {
                best = format;
            }
        }
        return best;
    }

    /** Best audio-only format with a direct URL. */
    public VideoFormat bestAudio() {
        VideoFormat best = null;
        for (VideoFormat format : allFormats()) {
            if (!format.hasDirectUrl() || !format.isAudio()) {
                continue;
            }
            if (best == null || format.bitrate > best.bitrate) {
                best = format;
            }
        }
        return best;
    }

    public List<VideoFormat> allFormats() {
        List<VideoFormat> all = new ArrayList<>(formats.size() + adaptiveFormats.size());
        all.addAll(formats);
        all.addAll(adaptiveFormats);
        return all;
    }

    /**
     * Picks a caption track. With no language, prefers a manual track, then any track.
     * With a language, matches "en" to "en", "en-US"; a manual track wins over ASR.
     */
    public CaptionTrack captionTrack(String languageCode) {
        if (captions.isEmpty()) {
            return null;
        }
        if (languageCode == null || languageCode.length() == 0) {
            for (CaptionTrack track : captions) {
                if (!track.isAutoGenerated()) {
                    return track;
                }
            }
            return captions.get(0);
        }
        String wanted = languageCode.toLowerCase(Locale.US);
        CaptionTrack auto = null;
        for (CaptionTrack track : captions) {
            if (track.languageCode == null) {
                continue;
            }
            String code = track.languageCode.toLowerCase(Locale.US);
            boolean match = code.equals(wanted) || code.startsWith(wanted + "-")
                    || wanted.startsWith(code + "-");
            if (!match) {
                continue;
            }
            if (!track.isAutoGenerated()) {
                return track;
            }
            if (auto == null) {
                auto = track;
            }
        }
        return auto;
    }
}
