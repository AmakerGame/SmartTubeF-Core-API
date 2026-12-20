package com.eds.smarttubef.api.android;

import org.json.JSONObject;

/** Badge from the Elements layer ("AI", "New", hashtags and so on). */
public final class Badge {
    public final String text;
    public final String style;
    public final String iconName;
    public final String accessibilityLabel;

    public Badge(String text, String style, String iconName, String accessibilityLabel) {
        this.text = text;
        this.style = style;
        this.iconName = iconName;
        this.accessibilityLabel = accessibilityLabel;
    }

    /**
     * Text of the made-with-AI chip. For the official app it is "AI" with style
     * "BADGE_METADATA" (video ubI47E4roVs, live test).
     */
    public boolean isAiBadge() {
        if (text != null) {
            String value = text.trim();
            if (value.equalsIgnoreCase("AI") || value.equalsIgnoreCase("Made with AI")) {
                return true;
            }
        }
        if (accessibilityLabel != null) {
            String lower = accessibilityLabel.toLowerCase(java.util.Locale.US);
            if (lower.contains("made with ai")) {
                return true;
            }
        }
        return false;
    }

    /** Parses {"badgeViewModel": {...}}. */
    static Badge parseBadgeViewModel(JSONObject model) {
        if (model == null) {
            return null;
        }
        String label = Json.str(model, "rendererContext", "accessibilityContext", "label");
        String text = Json.str(model, "badgeText");
        if (text == null) {
            text = label;
        }
        return new Badge(text, Json.str(model, "badgeStyle"), Json.str(model, "iconName"), label);
    }

    @Override
    public String toString() {
        return text + " (" + style + ")";
    }
}
