package com.eds.smarttubef.api.android;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** One video row from search. */
public final class SearchItem {
    public final String videoId;
    public final String title;
    public final String channelName;
    public final String channelId;
    public final String durationText;
    public final String viewsText;
    public final String publishedText;
    public final String thumbnailUrl;

    public SearchItem(String videoId, String title, String channelName, String channelId,
                      String durationText, String viewsText, String publishedText, String thumbnailUrl) {
        this.videoId = videoId;
        this.title = title;
        this.channelName = channelName;
        this.channelId = channelId;
        this.durationText = durationText;
        this.viewsText = viewsText;
        this.publishedText = publishedText;
        this.thumbnailUrl = thumbnailUrl;
    }

    public static List<SearchItem> parseList(JSONObject root) {
        List<SearchItem> result = new ArrayList<>();
        if (root == null) {
            return result;
        }
        List<JSONObject> rows = new ArrayList<>();
        Json.collect(root, "compactVideoRenderer", rows);
        Json.collect(root, "videoRenderer", rows);
        LinkedHashMap<String, SearchItem> unique = new LinkedHashMap<>();
        for (JSONObject row : rows) {
            String videoId = Json.str(row, "videoId");
            if (videoId == null || videoId.length() == 0 || unique.containsKey(videoId)) {
                continue;
            }
            String title = Json.textAt(row, "title");
            String channel = Json.textAt(row, "longBylineText");
            if (channel == null) {
                channel = Json.textAt(row, "ownerText");
            }
            if (channel == null) {
                channel = Json.textAt(row, "shortBylineText");
            }
            String channelId = Json.str(row, "longBylineText", "runs", 0,
                    "navigationEndpoint", "browseEndpoint", "browseId");
            if (channelId == null) {
                channelId = Json.str(row, "ownerText", "runs", 0,
                        "navigationEndpoint", "browseEndpoint", "browseId");
            }
            if (channelId == null) {
                channelId = Json.str(row, "shortBylineText", "runs", 0,
                        "navigationEndpoint", "browseEndpoint", "browseId");
            }
            String views = Json.textAt(row, "viewCountText");
            if (views == null) {
                views = Json.textAt(row, "shortViewCountText");
            }
            unique.put(videoId, new SearchItem(
                    videoId,
                    title,
                    channel,
                    channelId,
                    Json.textAt(row, "lengthText"),
                    views,
                    Json.textAt(row, "publishedTimeText"),
                    Json.thumbUrl(row)));
        }
        result.addAll(unique.values());
        return result;
    }
}
