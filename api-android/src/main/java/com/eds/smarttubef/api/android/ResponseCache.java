package com.eds.smarttubef.api.android;

import java.util.Iterator;
import java.util.LinkedHashMap;

/** Small synchronized LRU cache with a time limit. Used to cut repeated API calls. */
final class ResponseCache {
    private static final class Entry {
        final Object value;
        final long expiresAt;

        Entry(Object value, long expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }
    }

    private final int maxEntries;
    private final long ttlMs;
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    ResponseCache(int maxEntries, long ttlMs) {
        this.maxEntries = maxEntries;
        this.ttlMs = ttlMs;
    }

    synchronized Object get(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expiresAt) {
            entries.remove(key);
            return null;
        }
        return entry.value;
    }

    synchronized void put(String key, Object value) {
        if (ttlMs <= 0 || maxEntries <= 0 || value == null) {
            return;
        }
        entries.put(key, new Entry(value, System.currentTimeMillis() + ttlMs));
        while (entries.size() > maxEntries) {
            Iterator<String> iterator = entries.keySet().iterator();
            if (!iterator.hasNext()) {
                break;
            }
            iterator.next();
            iterator.remove();
        }
    }

    synchronized void clear() {
        entries.clear();
    }
}
