package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Parsed watch page metadata: title, views, badges and the AI chip. */
public final class WatchInfo {
    public final String videoId;
    public final String title;
    public final String channelName;
    public final String channelId;
    public final String viewCountText;
    public final List<Badge> badges;
    /** True when the metadata has the Elements badge with text "AI". */
    public final boolean aiBadge;

    public WatchInfo(String videoId, String title, String channelName, String channelId, String viewCountText,
                     List<Badge> badges, boolean aiBadge) {
        this.videoId = videoId;
        this.title = title;
        this.channelName = channelName;
        this.channelId = channelId;
        this.viewCountText = viewCountText;
        this.badges = Collections.unmodifiableList(badges);
        this.aiBadge = aiBadge;
    }

    /** First AI badge, or null. */
    public Badge findAiBadge() {
        for (Badge badge : badges) {
            if (badge.isAiBadge()) {
                return badge;
            }
        }
        return null;
    }

    public static WatchInfo parse(JSONObject root, String videoId) {
        if (root == null) {
            return new WatchInfo(videoId, null, null, null, null, new ArrayList<Badge>(), false);
        }
        JSONObject metadata = Json.find(root, "videoMetadataViewModel");
        String title = null;
        String views = null;
        String channel = null;
        String channelId = null;
        List<Badge> badges = new ArrayList<>();

        if (metadata != null) {
            title = Json.textAt(metadata, "title");
            views = Json.textAt(metadata, "videoSubtitle", "videoSubtitleViewModel", "viewCount");
            JSONArray prefixed = Json.arr(metadata, "videoSubtitle", "videoSubtitleViewModel", "prefixedBadges");
            if (prefixed != null) {
                for (int i = 0; i < prefixed.length(); i++) {
                    JSONObject item = prefixed.optJSONObject(i);
                    Badge badge = Badge.parseBadgeViewModel(Json.obj(item, "badgeViewModel"));
                    if (badge != null) {
                        badges.add(badge);
                    }
                }
            }
            JSONArray videoBadges = Json.arr(metadata, "videoBadges");
            if (videoBadges != null) {
                for (int i = 0; i < videoBadges.length(); i++) {
                    JSONObject item = videoBadges.optJSONObject(i);
                    JSONObject model = Json.obj(item, "videoBadgeViewModel");
                    if (model == null) {
                        continue;
                    }
                    String label = Json.str(model, "label");
                    if (label != null) {
                        badges.add(new Badge(label, Json.str(model, "style"), null,
                                Json.str(model, "accessibilityLabel")));
                    }
                }
            }
        }

        JSONObject channelHeader = Json.find(root, "channelBarHeaderViewModel");
        if (channelHeader != null) {
            // Two layouts seen live: attributedTitle (Rick Astley) and title (NEOUS).
            channel = Json.textAt(channelHeader, "attributedTitle");
            if (channel == null) {
                channel = Json.textAt(channelHeader, "title");
            }
            channelId = Json.str(channelHeader, "onTap", "innertubeCommand", "browseEndpoint", "browseId");
        }

        // Web client answers use classic renderers and metadataBadgeRenderer.
        // The primary renderer is not always at contents[0]: ads can add empty slots.
        JSONObject webPrimary = Json.find(root, "videoPrimaryInfoRenderer");
        if (webPrimary != null) {
            if (title == null) {
                title = Json.textAt(webPrimary, "title");
            }
            if (views == null) {
                views = Json.textAt(webPrimary, "viewCount", "videoViewCountRenderer", "viewCount");
            }
            JSONArray webBadges = Json.arr(webPrimary, "badges");
            if (webBadges != null) {
                for (int i = 0; i < webBadges.length(); i++) {
                    JSONObject wrapper = webBadges.optJSONObject(i);
                    JSONObject renderer = Json.obj(wrapper, "metadataBadgeRenderer");
                    if (renderer != null) {
                        addRendererBadge(badges, renderer);
                    }
                }
            }
        }
        JSONObject webOwner = Json.find(root, "videoOwnerRenderer");
        if (webOwner != null) {
            if (channel == null) {
                channel = Json.textAt(webOwner, "title");
            }
            if (channelId == null) {
                channelId = Json.str(webOwner, "navigationEndpoint", "browseEndpoint", "browseId");
            }
        }
        if (badges.isEmpty()) {
            badges.addAll(findLegacyBadges(root));
        }

        boolean ai = false;
        for (Badge badge : badges) {
            if (badge.isAiBadge()) {
                ai = true;
                break;
            }
        }
        return new WatchInfo(videoId, title, channel, channelId, views, badges, ai);
    }

    private static void addRendererBadge(List<Badge> result, JSONObject renderer) {
        String label = Json.str(renderer, "label");
        String style = Json.str(renderer, "style", "styleType");
        String icon = Json.str(renderer, "icon", "iconType");
        String a11y = Json.str(renderer, "accessibility", "accessibilityData", "label");
        result.add(new Badge(label != null ? label : a11y, style, icon, a11y));
    }

    private static List<Badge> findLegacyBadges(JSONObject root) {
        List<Badge> result = new ArrayList<>();
        List<JSONObject> found = new ArrayList<>();
        Json.collect(root, "metadataBadgeRenderer", found);
        for (JSONObject renderer : found) {
            addRendererBadge(result, renderer);
        }
        return result;
    }

}
