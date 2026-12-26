package obtuseloot.persistence;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers what was last stored for recent records, so saving an unchanged item again is not another write.
 * Switching held items saves the same item from more than one place, and autosave covers every loaded item.
 * The server thread asks; the thread that stored the record remembers.
 */
final class WrittenPayloads {
    private static final int REMEMBERED = 512;
    private final Map<String, String> payloads = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> eldest) { return size() > REMEMBERED; }
    };

    /** Whether the record was last stored with exactly this payload. */
    synchronized boolean holds(String key, String payload) { return payload.equals(payloads.get(key)); }

    /** Only for a record that is stored; a write that failed is never remembered. */
    synchronized void remember(String key, String payload) { payloads.put(key, payload); }

    synchronized void forget(String key) { payloads.remove(key); }
}
