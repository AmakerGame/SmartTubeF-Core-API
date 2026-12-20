package com.eds.smarttubef.api.android;

/**
 * Watch data from the WEB client (the web page layout): title, views, channel,
 * badges (including the web "AI" badge) and the "Made with AI" disclosure.
 * Both parts come from one small field-masked next request.
 */
public final class WebInfo {
    public final WatchInfo watch;
    public final AiDisclosure aiDisclosure;

    public WebInfo(WatchInfo watch, AiDisclosure aiDisclosure) {
        this.watch = watch;
        this.aiDisclosure = aiDisclosure == null
                ? new AiDisclosure(false, null, null, null, null) : aiDisclosure;
    }

    public boolean hasAiBadge() {
        return watch != null && watch.aiBadge;
    }

    public boolean isMadeWithAi() {
        return aiDisclosure.isMadeWithAi();
    }
}
