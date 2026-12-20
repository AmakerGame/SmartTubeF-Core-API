package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** One page of comments and the token for the next page. */
public final class CommentsPage {
    public final List<CommentItem> comments;
    public final String continuation;

    public CommentsPage(List<CommentItem> comments, String continuation) {
        this.comments = Collections.unmodifiableList(comments);
        this.continuation = continuation;
    }

    public boolean hasMore() {
        return continuation != null && continuation.length() > 0;
    }

    /** Finds the comment panel continuation token in a watch next answer. */
    public static String findCommentContinuation(JSONObject nextRoot) {
        if (nextRoot == null) {
            return null;
        }
        JSONArray panels = nextRoot.optJSONArray("engagementPanels");
        if (panels == null) {
            return null;
        }
        for (int i = 0; i < panels.length(); i++) {
            JSONObject panel = panels.optJSONObject(i);
            JSONObject renderer = Json.obj(panel, "engagementPanelSectionListRenderer");
            if (renderer == null) {
                continue;
            }
            if (!"comment-item-section".equals(Json.str(renderer, "panelIdentifier"))) {
                continue;
            }
            JSONArray continuations = Json.arr(renderer, "content", "sectionListRenderer", "continuations");
            if (continuations == null) {
                continue;
            }
            for (int j = 0; j < continuations.length(); j++) {
                JSONObject item = continuations.optJSONObject(j);
                String token = Json.str(item, "reloadContinuationData", "continuation");
                if (token == null) {
                    token = Json.str(item, "nextContinuationData", "continuation");
                }
                if (token != null && token.length() > 0) {
                    return token;
                }
            }
        }
        return null;
    }

    public static CommentsPage parse(JSONObject root, String continuation) {
        List<CommentItem> items = CommentItem.parseList(root);
        return new CommentsPage(items, findNextContinuation(root));
    }

    /** Finds the next page token inside continuationContents; ignores reply tokens. */
    private static String findNextContinuation(Object node) {
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            JSONObject section = object.optJSONObject("sectionListContinuation");
            if (section != null) {
                JSONArray contents = section.optJSONArray("contents");
                if (contents != null) {
                    for (int i = 0; i < contents.length(); i++) {
                        JSONObject item = contents.optJSONObject(i);
                        JSONObject sectionRenderer = Json.obj(item, "itemSectionRenderer");
                        if (sectionRenderer == null) {
                            continue;
                        }
                        JSONArray continuations = sectionRenderer.optJSONArray("continuations");
                        if (continuations == null) {
                            continue;
                        }
                        for (int j = 0; j < continuations.length(); j++) {
                            String token = Json.str(continuations.optJSONObject(j),
                                    "nextContinuationData", "continuation");
                            if (token != null && token.length() > 0) {
                                return token;
                            }
                        }
                    }
                }
            }
        }
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                Object value = object.opt(keys.next());
                if (value instanceof JSONObject || value instanceof JSONArray) {
                    String token = findNextContinuation(value);
                    if (token != null) {
                        return token;
                    }
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                String token = findNextContinuation(array.opt(i));
                if (token != null) {
                    return token;
                }
            }
        }
        return null;
    }

    /** Empty page helper. */
    public static CommentsPage empty() {
        return new CommentsPage(new ArrayList<CommentItem>(), null);
    }
}
