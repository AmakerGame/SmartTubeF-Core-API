package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses caption text from a timedtext URL. The Android client receives XML
 * (&lt;p t="ms" d="ms"&gt;text&lt;/p&gt;); HTML5 clients may receive &lt;text start="s" dur="s"&gt;.
 * JSON3 answers are handled too.
 */
final class TranscriptParser {
    private static final Pattern PTAG = Pattern.compile(
            "<(?:p|text)\\b([^>]*)>(.*?)</(?:p|text)>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TAG = Pattern.compile("<[^>]+>");
    private static final Pattern ATTR_T = Pattern.compile("\\b(t|start)\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ATTR_D = Pattern.compile("\\b(d|dur)\\s*=\\s*[\"']([^\"']+)[\"']");

    private TranscriptParser() {
    }

    static List<TranscriptSegment> parse(String body) {
        List<TranscriptSegment> segments = new ArrayList<>();
        if (body == null) {
            return segments;
        }
        String trimmed = body.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseJson(trimmed, segments);
            return segments;
        }
        Matcher matcher = PTAG.matcher(body);
        while (matcher.find()) {
            String attrs = matcher.group(1);
            String inner = matcher.group(2);
            long start = parseTime(attrs, ATTR_T);
            long duration = parseTime(attrs, ATTR_D);
            String text = TAG.matcher(inner).replaceAll("");
            text = unescape(text).trim();
            if (text.length() > 0) {
                segments.add(new TranscriptSegment(start, duration, text));
            }
        }
        return segments;
    }

    private static long parseTime(String attrs, Pattern pattern) {
        Matcher matcher = pattern.matcher(attrs);
        if (!matcher.find()) {
            return 0L;
        }
        String name = matcher.group(1).toLowerCase();
        String value = matcher.group(2).trim();
        try {
            double number = Double.parseDouble(value);
            // "t"/"d" are milliseconds; "start"/"dur" are seconds.
            boolean seconds = "start".equals(name) || "dur".equals(name);
            return Math.round(seconds ? number * 1000.0 : number);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static void parseJson(String trimmed, List<TranscriptSegment> segments) {
        try {
            JSONObject json = trimmed.startsWith("[")
                    ? new JSONObject("{\"events\":" + trimmed + "}")
                    : new JSONObject(trimmed);
            JSONArray events = json.optJSONArray("events");
            if (events == null) {
                return;
            }
            for (int i = 0; i < events.length(); i++) {
                JSONObject event = events.optJSONObject(i);
                if (event == null) {
                    continue;
                }
                long start = event.optLong("tStartMs", 0L);
                long duration = event.optLong("dDurationMs", 0L);
                StringBuilder builder = new StringBuilder();
                JSONArray segs = event.optJSONArray("segs");
                if (segs != null) {
                    for (int j = 0; j < segs.length(); j++) {
                        JSONObject seg = segs.optJSONObject(j);
                        if (seg != null) {
                            builder.append(seg.optString("utf8", ""));
                        }
                    }
                }
                String text = unescape(builder.toString()).trim();
                if (text.length() > 0) {
                    segments.add(new TranscriptSegment(start, duration, text));
                }
            }
        } catch (JSONException ignored) {
            // Not JSON3. Keep what we parsed.
        }
    }

    /** Decodes the common XML entities in caption text. */
    static String unescape(String value) {
        if (value == null || value.indexOf('&') < 0) {
            return value;
        }
        StringBuilder builder = new StringBuilder(value.length());
        int index = 0;
        while (index < value.length()) {
            char c = value.charAt(index);
            if (c == '&') {
                int end = value.indexOf(';', index + 1);
                if (end > index && end - index <= 10) {
                    String entity = value.substring(index + 1, end);
                    String decoded = decodeEntity(entity);
                    if (decoded != null) {
                        builder.append(decoded);
                        index = end + 1;
                        continue;
                    }
                }
            }
            builder.append(c);
            index++;
        }
        return builder.toString();
    }

    private static String decodeEntity(String entity) {
        String lower = entity.toLowerCase();
        if ("amp".equals(lower)) {
            return "&";
        }
        if ("lt".equals(lower)) {
            return "<";
        }
        if ("gt".equals(lower)) {
            return ">";
        }
        if ("quot".equals(lower)) {
            return "\"";
        }
        if ("apos".equals(lower) || "#39".equals(lower)) {
            return "'";
        }
        if ("nbsp".equals(lower)) {
            return " ";
        }
        try {
            if (lower.startsWith("#x")) {
                return new String(Character.toChars(Integer.parseInt(lower.substring(2), 16)));
            }
            if (lower.startsWith("#")) {
                return new String(Character.toChars(Integer.parseInt(lower.substring(1))));
            }
        } catch (RuntimeException ignored) {
            // Bad numeric entity. Leave the text as is.
        }
        return null;
    }
}
