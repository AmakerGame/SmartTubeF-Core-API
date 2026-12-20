package com.eds.smarttubef.api.android;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/**
 * Error from an InnerTube call. Holds the HTTP status and the server message,
 * for example "Precondition check failed." or "This video is unavailable".
 */
public class InnerTubeException extends IOException {
    public final String method;
    public final int httpCode;
    public final boolean retryable;

    public InnerTubeException(String method, int httpCode, String message, boolean retryable) {
        super(message);
        this.method = method;
        this.httpCode = httpCode;
        this.retryable = retryable;
    }

    /** Builds an error and reads "error.message" from the answer body when it is JSON. */
    public static InnerTubeException fromHttp(String method, int httpCode, String body) {
        String message = "InnerTube " + method + " failed: HTTP " + httpCode;
        if (body != null && body.length() > 0) {
            try {
                JSONObject json = new JSONObject(body);
                JSONObject error = json.optJSONObject("error");
                if (error != null) {
                    String detail = error.optString("message", "");
                    if (detail.length() > 0) {
                        message = message + " (" + detail + ")";
                    }
                }
            } catch (JSONException ignored) {
                // Body is not JSON. Keep the HTTP status message.
            }
        }
        boolean retryable = httpCode == 429 || httpCode >= 500;
        return new InnerTubeException(method, httpCode, message, retryable);
    }
}
