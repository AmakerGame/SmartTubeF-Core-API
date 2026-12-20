package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Null-safe helpers for JSONObject trees. */
final class Json {
    private Json() {
    }

    /** Walks a path of String keys and Integer indexes. Returns null when a step is missing. */
    static Object dig(Object root, Object... path) {
        Object current = root;
        for (Object key : path) {
            if (current == null || current == JSONObject.NULL) {
                return null;
            }
            if (key instanceof String) {
                if (!(current instanceof JSONObject)) {
                    return null;
                }
                current = ((JSONObject) current).opt((String) key);
            } else if (key instanceof Integer) {
                if (!(current instanceof JSONArray)) {
                    return null;
                }
                JSONArray array = (JSONArray) current;
                int index = ((Integer) key).intValue();
                if (index < 0 || index >= array.length()) {
                    return null;
                }
                current = array.opt(index);
            } else {
                return null;
            }
            if (current == JSONObject.NULL) {
                return null;
            }
        }
        return current;
    }

    static JSONObject obj(Object root, Object... path) {
        Object value = dig(root, path);
        return value instanceof JSONObject ? (JSONObject) value : null;
    }

    static JSONArray arr(Object root, Object... path) {
        Object value = dig(root, path);
        return value instanceof JSONArray ? (JSONArray) value : null;
    }

    static String str(Object root, Object... path) {
        Object value = dig(root, path);
        return value instanceof String ? (String) value : null;
    }

    /**
     * Text of a YouTube node: a plain string, {"content": ...}, {"simpleText": ...},
     * {"runs": [{"text": ...}]} or {"text": ...}.
     */
    static String text(Object node) {
        if (node == null || node == JSONObject.NULL) {
            return null;
        }
        if (node instanceof String) {
            return (String) node;
        }
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            if (object.has("content") && !object.isNull("content")) {
                return object.optString("content", null);
            }
            if (object.has("simpleText") && !object.isNull("simpleText")) {
                return object.optString("simpleText", null);
            }
            JSONArray runs = object.optJSONArray("runs");
            if (runs != null) {
                StringBuilder builder = new StringBuilder();
                for (int i = 0; i < runs.length(); i++) {
                    JSONObject run = runs.optJSONObject(i);
                    if (run != null) {
                        builder.append(run.optString("text", ""));
                    }
                }
                return builder.toString();
            }
            if (object.has("text") && !object.isNull("text")) {
                return object.optString("text", null);
            }
            return null;
        }
        if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < array.length(); i++) {
                String part = text(array.opt(i));
                if (part != null) {
                    builder.append(part);
                }
            }
            return builder.toString();
        }
        return String.valueOf(node);
    }

    static String textAt(Object root, Object... path) {
        return text(dig(root, path));
    }

    /** Best thumbnail URL from {"thumbnails":[...]} or {"thumbnail":{"thumbnails":[...]}}. */
    static String thumbUrl(Object owner) {
        Object thumbs = dig(owner, "thumbnails");
        if (thumbs == null) {
            thumbs = dig(owner, "thumbnail", "thumbnails");
        }
        if (!(thumbs instanceof JSONArray)) {
            return null;
        }
        JSONArray array = (JSONArray) thumbs;
        String best = null;
        int bestWidth = -1;
        for (int i = 0; i < array.length(); i++) {
            JSONObject tile = array.optJSONObject(i);
            if (tile == null) {
                continue;
            }
            String url = tile.optString("url", null);
            int width = tile.optInt("width", 0);
            if (url != null && width >= bestWidth) {
                best = url;
                bestWidth = width;
            }
        }
        return best;
    }

    /** Collects every JSONObject stored under a key, in document order. */
    static void collect(Object node, String key, List<JSONObject> out) {
        if (node instanceof JSONObject) {
            JSONObject object = (JSONObject) node;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String name = keys.next();
                Object value = object.opt(name);
                if (key.equals(name) && value instanceof JSONObject) {
                    out.add((JSONObject) value);
                }
                if (value instanceof JSONObject || value instanceof JSONArray) {
                    collect(value, key, out);
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray array = (JSONArray) node;
            for (int i = 0; i < array.length(); i++) {
                Object value = array.opt(i);
                if (value instanceof JSONObject || value instanceof JSONArray) {
                    collect(value, key, out);
                }
            }
        }
    }

    /** First JSONObject stored under a key, or null. */
    static JSONObject find(Object node, String key) {
        List<JSONObject> found = new ArrayList<>();
        collect(node, key, found);
        return found.isEmpty() ? null : found.get(0);
    }
}
