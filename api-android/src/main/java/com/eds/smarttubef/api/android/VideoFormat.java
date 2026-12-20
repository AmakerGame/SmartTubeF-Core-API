package com.eds.smarttubef.api.android;

import org.json.JSONObject;

/** One media format from player.streamingData. */
public final class VideoFormat {
    public final int itag;
    public final String mimeType;
    public final String quality;
    public final String qualityLabel;
    public final int width;
    public final int height;
    public final int fps;
    public final long bitrate;
    public final String url;
    public final long contentLength;
    public final String audioQuality;
    public final String audioSampleRate;
    public final int audioChannels;

    public VideoFormat(int itag, String mimeType, String quality, String qualityLabel, int width, int height,
                       int fps, long bitrate, String url, long contentLength, String audioQuality,
                       String audioSampleRate, int audioChannels) {
        this.itag = itag;
        this.mimeType = mimeType;
        this.quality = quality;
        this.qualityLabel = qualityLabel;
        this.width = width;
        this.height = height;
        this.fps = fps;
        this.bitrate = bitrate;
        this.url = url;
        this.contentLength = contentLength;
        this.audioQuality = audioQuality;
        this.audioSampleRate = audioSampleRate;
        this.audioChannels = audioChannels;
    }

    public boolean isVideo() {
        return mimeType != null && mimeType.startsWith("video/");
    }

    public boolean isAudio() {
        return mimeType != null && mimeType.startsWith("audio/");
    }

    public boolean hasDirectUrl() {
        return url != null && url.length() > 0;
    }

    static VideoFormat parse(JSONObject format) {
        if (format == null) {
            return null;
        }
        return new VideoFormat(
                format.optInt("itag", 0),
                Json.str(format, "mimeType"),
                Json.str(format, "quality"),
                Json.str(format, "qualityLabel"),
                format.optInt("width", 0),
                format.optInt("height", 0),
                format.optInt("fps", 0),
                parseLong(format.optString("bitrate", "0")),
                Json.str(format, "url"),
                parseLong(format.optString("contentLength", "0")),
                Json.str(format, "audioQuality"),
                Json.str(format, "audioSampleRate"),
                format.optInt("audioChannels", 0));
    }

    static long parseLong(String value) {
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
