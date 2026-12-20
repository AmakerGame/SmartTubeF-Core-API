package com.eds.smarttubef.api.android;

/**
 * Device data that the official app reports to YouTube.
 * The defaults copy a Samsung Galaxy S22 Ultra (SM-S908E) on Android 11 (API 30).
 * This is the device set that yt-dlp and SmartTube use for the ANDROID client.
 */
public final class DeviceProfile {
    public final String androidRelease;
    public final String sdkVersion;
    public final String model;
    public final String make;
    public final String buildId;

    public DeviceProfile(String androidRelease, String sdkVersion, String model, String make, String buildId) {
        this.androidRelease = androidRelease;
        this.sdkVersion = sdkVersion;
        this.model = model;
        this.make = make;
        this.buildId = buildId;
    }

    public static DeviceProfile samsungS22Ultra() {
        return new DeviceProfile("11", "30", "SM-S908E", "samsung", "TP1A.220624.014");
    }

    public String userAgent(String locale) {
        return AndroidClient.userAgent(androidRelease, locale, model, buildId);
    }
}
