package com.eds.smarttubef.api.android;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * InnerTube clients used by the fork.
 *
 * <ul>
 *   <li>{@link #ANDROID} — official app 21.49.128. Returns SABR only for adaptive formats.</li>
 *   <li>{@link #IOS} — fallback that returns direct URLs for all adaptive formats (live test).</li>
 *   <li>{@link #ANDROID_VR} — fallback that returns direct URLs for all adaptive formats (live test).</li>
 *   <li>{@link #WEB} — used for the description panel with the "Made with AI" block.</li>
 * </ul>
 */
public enum ClientType {
    ANDROID("ANDROID", AndroidClient.CLIENT_VERSION, true),
    IOS("IOS", "20.47.4", false),
    ANDROID_VR("ANDROID_VR", "1.62.27", false),
    WEB("WEB", "2.20261201.01.00", false);

    public final String clientName;
    public final String clientVersion;
    public final boolean sendsAndroidHeaders;

    ClientType(String clientName, String clientVersion, boolean sendsAndroidHeaders) {
        this.clientName = clientName;
        this.clientVersion = clientVersion;
        this.sendsAndroidHeaders = sendsAndroidHeaders;
    }

    /** User agent for this client. Values are taken from live probes. */
    public String userAgent(DeviceProfile profile, String locale) {
        switch (this) {
            case ANDROID:
                return profile.userAgent(locale);
            case ANDROID_VR:
                return "com.google.android.apps.youtube.vr.oculus/" + clientVersion
                        + " (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip";
            case IOS:
                return "com.google.ios.youtube/" + clientVersion
                        + " (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)";
            case WEB:
            default:
                return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                        + "(KHTML, like Gecko) Chrome/131.0 Safari/537.36";
        }
    }

    /** Fills the InnerTube "context.client" block for this client. */
    void fillClient(JSONObject client, DeviceProfile profile, String language, String country,
                    int utcOffsetMinutes) throws JSONException {
        String locale = language + "_" + country;
        client.put("clientName", clientName);
        client.put("clientVersion", clientVersion);
        client.put("hl", language);
        client.put("gl", country);
        client.put("utcOffsetMinutes", utcOffsetMinutes);

        switch (this) {
            case ANDROID:
                client.put("androidSdkVersion", parseInt(profile.sdkVersion, 30));
                client.put("osName", "Android");
                client.put("osVersion", profile.androidRelease);
                client.put("deviceMake", profile.make);
                client.put("deviceModel", profile.model);
                client.put("userAgent", profile.userAgent(locale));
                break;
            case ANDROID_VR:
                client.put("androidSdkVersion", 32);
                client.put("osName", "Android");
                client.put("osVersion", "12L");
                client.put("deviceMake", "Oculus");
                client.put("deviceModel", "Quest 3");
                client.put("userAgent", userAgent(profile, locale));
                break;
            case IOS:
                client.put("deviceMake", "Apple");
                client.put("deviceModel", "iPhone16,2");
                client.put("osName", "iPhone");
                client.put("osVersion", "18.1.0.22B83");
                break;
            case WEB:
            default:
                break;
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
