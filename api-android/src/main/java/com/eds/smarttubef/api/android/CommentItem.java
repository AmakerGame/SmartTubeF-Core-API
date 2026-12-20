package com.eds.smarttubef.api.android;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** One comment from the comment panel continuation answer. */
public final class CommentItem {
    public final String commentId;
    public final String author;
    public final String authorChannelId;
    public final String text;
    public final String publishedTime;
    public final String likeCount;
    public final String replyCount;
    public final boolean creator;

    public CommentItem(String commentId, String author, String authorChannelId, String text,
                       String publishedTime, String likeCount, String replyCount, boolean creator) {
        this.commentId = commentId;
        this.author = author;
        this.authorChannelId = authorChannelId;
        this.text = text;
        this.publishedTime = publishedTime;
        this.likeCount = likeCount;
        this.replyCount = replyCount;
        this.creator = creator;
    }

    /** Parses commentEntityPayload objects from frameworkUpdates.entityBatchUpdate.mutations. */
    public static List<CommentItem> parseList(JSONObject root) {
        List<CommentItem> result = new ArrayList<>();
        if (root == null) {
            return result;
        }
        List<JSONObject> payloads = new ArrayList<>();
        Json.collect(root, "commentEntityPayload", payloads);
        LinkedHashMap<String, CommentItem> unique = new LinkedHashMap<>();
        for (JSONObject payload : payloads) {
            String commentId = Json.str(payload, "properties", "commentId");
            if (commentId == null || commentId.length() == 0) {
                commentId = Json.str(payload, "key");
            }
            if (commentId == null || unique.containsKey(commentId)) {
                continue;
            }
            String author = Json.str(payload, "author", "displayName");
            String authorChannelId = Json.str(payload, "author", "channelId");
            String text = Json.textAt(payload, "properties", "content");
            if (text == null) {
                text = Json.textAt(payload, "properties", "redactedText");
            }
            String likeCount = Json.str(payload, "toolbar", "likeCountLiked");
            if (likeCount == null) {
                likeCount = Json.str(payload, "toolbar", "likeCountNotliked");
            }
            unique.put(commentId, new CommentItem(
                    commentId,
                    author,
                    authorChannelId,
                    text,
                    Json.str(payload, "properties", "publishedTime"),
                    likeCount,
                    Json.str(payload, "toolbar", "replyCount"),
                    Json.obj(payload, "author") != null
                            && Json.obj(payload, "author").optBoolean("isCreator", false)));
        }
        result.addAll(unique.values());
        return result;
    }
}
