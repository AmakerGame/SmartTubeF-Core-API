package com.eds.smarttubef.api.android;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * "Made with AI" disclosure from the description panel
 * (howThisWasMadeSectionViewModel). The API client WEB returns it with a field mask.
 */
public final class AiDisclosure {
    public final boolean present;
    public final String sectionTitle;
    public final String header;
    public final String bodyText;
    public final String learnMoreUrl;

    public AiDisclosure(boolean present, String sectionTitle, String header, String bodyText, String learnMoreUrl) {
        this.present = present;
        this.sectionTitle = sectionTitle;
        this.header = header;
        this.bodyText = bodyText;
        this.learnMoreUrl = learnMoreUrl;
    }

    /**
     * The API client only returns this block for videos that carry the label,
     * so presence already means "Made with AI". The checks keep the result safe
     * for localized text: the help link answer/15447836 is always the same.
     */
    public boolean isMadeWithAi() {
        if (!present) {
            return false;
        }
        if (learnMoreUrl != null && learnMoreUrl.contains("15447836")) {
            return true;
        }
        if (header != null && header.toLowerCase(Locale.US).contains("made with ai")) {
            return true;
        }
        if (bodyText != null) {
            String lower = bodyText.toLowerCase(Locale.US);
            if (lower.contains("made with ai") || lower.contains("altered or synthetic")) {
                return true;
            }
        }
        return true;
    }

    public static AiDisclosure parse(JSONObject root) {
        JSONObject section = Json.find(root, "howThisWasMadeSectionViewModel");
        if (section == null) {
            return new AiDisclosure(false, null, null, null, null);
        }
        String link = null;
        JSONArray runs = Json.arr(section, "bodyText", "commandRuns");
        if (runs != null) {
            for (int i = 0; i < runs.length(); i++) {
                JSONObject run = runs.optJSONObject(i);
                if (run == null) {
                    continue;
                }
                String url = Json.str(run, "onTap", "innertubeCommand", "urlEndpoint", "url");
                if (url == null) {
                    url = Json.str(run, "onTap", "innertubeCommand", "commandMetadata",
                            "webCommandMetadata", "url");
                }
                if (url != null && url.length() > 0) {
                    link = normalize(url);
                    break;
                }
            }
        }
        return new AiDisclosure(true,
                Json.textAt(section, "sectionTitle"),
                Json.textAt(section, "bodyHeader"),
                Json.textAt(section, "bodyText"),
                link);
    }

    private static String normalize(String url) {
        if (url.startsWith("//")) {
            return "https:" + url;
        }
        return url;
    }
}
