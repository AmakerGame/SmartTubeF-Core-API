package com.eds.smarttubef.api.android;

/**
 * Storage for the InnerTube visitor id. The client saves the id from every response
 * and sends it back in later requests. The app can pass a SharedPreferences-backed
 * store; the default is in memory.
 */
public interface VisitorStore {
    /** Returns the saved visitor id, or null. */
    String load();

    /** Saves the visitor id. */
    void save(String visitorData);

    /** Default in-memory store. */
    final class Memory implements VisitorStore {
        private String visitorData;

        @Override
        public synchronized String load() {
            return visitorData;
        }

        @Override
        public synchronized void save(String visitorData) {
            if (visitorData != null && visitorData.length() > 0) {
                this.visitorData = visitorData;
            }
        }
    }
}
