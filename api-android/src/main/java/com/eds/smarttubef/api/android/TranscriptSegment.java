package com.eds.smarttubef.api.android;

/** One caption line with start time and duration in milliseconds. */
public final class TranscriptSegment {
    public final long startMs;
    public final long durationMs;
    public final String text;

    public TranscriptSegment(long startMs, long durationMs, String text) {
        this.startMs = startMs;
        this.durationMs = durationMs;
        this.text = text;
    }

    @Override
    public String toString() {
        return startMs + "ms " + text;
    }
}
