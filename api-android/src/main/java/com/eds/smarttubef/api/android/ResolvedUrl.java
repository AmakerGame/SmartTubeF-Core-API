package com.eds.smarttubef.api.android;

import org.json.JSONObject;

/** Parsed answer of navigation/resolve_url. */
public final class ResolvedUrl {
    public final String videoId;
    public final String playlistId;
    public final String browseId;
    public final String searchQuery;
    public final String url;
    public final String canonicalUrl;

    public ResolvedUrl(String videoId, String playlistId, String browseId, String searchQuery,
                       String url, String canonicalUrl) {
        this.videoId = videoId;
        this.playlistId = playlistId;
        this.browseId = browseId;
        this.searchQuery = searchQuery;
        this.url = url;
        this.canonicalUrl = canonicalUrl;
    }

    public boolean hasVideo() {
        return videoId != null && videoId.length() > 0;
    }

    public static ResolvedUrl parse(JSONObject root) {
        if (root == null) {
            return new ResolvedUrl(null, null, null, null, null, null);
        }
        JSONObject endpoint = root.optJSONObject("endpoint");
        if (endpoint == null) {
            endpoint = root;
        }
        JSONObject watch = endpoint.optJSONObject("watchEndpoint");
        JSONObject browse = endpoint.optJSONObject("browseEndpoint");
        JSONObject search = endpoint.optJSONObject("searchEndpoint");
        JSONObject urlEndpoint = endpoint.optJSONObject("urlEndpoint");
        return new ResolvedUrl(
                watch != null ? Json.str(watch, "videoId") : null,
                watch != null ? Json.str(watch, "playlistId") : null,
                browse != null ? Json.str(browse, "browseId") : null,
                search != null ? Json.str(search, "query") : null,
                urlEndpoint != null ? Json.str(urlEndpoint, "url") : null,
                browse != null ? Json.str(browse, "canonicalBaseUrl") : null);
    }
}
