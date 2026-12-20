package com.eds.smarttubef.api.android;

/**
 * Constants taken from the official YouTube for Android app, version 21.49.128
 * (com.google.android.youtube, versionCode 1561319616, targetSdk 37).
 *
 * <p>Source: string table of classes*.dex in youtube-21-49-128.apk.
 * The app talks to the private InnerTube API, not to the public Data API v3.</p>
 */
public final class AndroidClient {
    /** Package name of the official app. The user agent starts with it. */
    public static final String PACKAGE = "com.google.android.youtube";

    /** InnerTube client name sent in the request context. */
    public static final String CLIENT_NAME = "ANDROID";

    /** Client version. It equals the app version name. */
    public static final String CLIENT_VERSION = "21.49.128";

    /** Number for the X-Youtube-Client-Name header (ANDROID = 3). */
    public static final int CLIENT_ID = 3;

    /** InnerTube key of the official Android app. Found as a literal in the dex. */
    public static final String API_KEY = "AIzaSyA8eiZmM1FaDVjRy-df2KTyQ_vz_yYM39w";

    /** Host the official app uses (see "https://youtubei.googleapis.com" in the dex). */
    public static final String API_HOST = "https://youtubei.googleapis.com/youtubei/v1/";

    /** Alternative host. It serves the same endpoints. */
    public static final String WWW_HOST = "https://www.youtube.com/youtubei/v1/";

    /** Value of the format version header. The app sends "2" with protobuf bodies. */
    public static final String API_FORMAT_VERSION = "2";

    /**
     * Request header that selects the InnerTube response format version.
     * Fixed in 21.49 fork: earlier code defined the name but never sent the header.
     * HTTP header names are case-insensitive; the dex string is checked in live tests.
     */
    public static final String HEADER_FORMAT_VERSION = "X-Goog-Api-Format-Version";

    public static final String HEADER_CLIENT_NAME = "X-Youtube-Client-Name";
    public static final String HEADER_CLIENT_VERSION = "X-Youtube-Client-Version";
    public static final String HEADER_VISITOR_ID = "X-Goog-Visitor-Id";
    public static final String HEADER_FIELD_MASK = "X-Goog-FieldMask";
    public static final String HEADER_USER_AGENT = "User-Agent";

    /** Cookie that holds the visitor id. */
    public static final String VISITOR_COOKIE = "VISITOR_INFO1_LIVE";

    private AndroidClient() {
    }

    /**
     * Builds the user agent the same way the official app does.
     * Example:
     * com.google.android.youtube/21.49.128 (Linux; U; Android 11; en_US; SM-S908E Build/TP1A.220624.014) gzip
     *
     * @param androidRelease value of Build.VERSION.RELEASE, for example "11"
     * @param locale         language and country, for example "en_US"
     * @param model          value of Build.MODEL, for example "SM-S908E"
     * @param buildId        value of Build.ID, for example "TP1A.220624.014"
     */
    public static String userAgent(String androidRelease, String locale, String model, String buildId) {
        return PACKAGE + "/" + CLIENT_VERSION
                + " (Linux; U; Android " + androidRelease
                + "; " + locale
                + "; " + model + " Build/" + buildId
                + ") gzip";
    }

    /** Full endpoint URL for a method on the default host, for example "player". */
    public static String endpoint(String method) {
        return endpoint(WWW_HOST, method);
    }

    /** Full endpoint URL for a method on a given host base. */
    public static String endpoint(String hostBase, String method) {
        return hostBase + method + "?key=" + API_KEY;
    }

    /** Hosts in fallback order. Both answer the same request in live tests. */
    public static String[] hosts() {
        return new String[]{WWW_HOST, API_HOST};
    }
}
