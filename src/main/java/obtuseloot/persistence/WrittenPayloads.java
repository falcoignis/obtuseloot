package obtuseloot.persistence;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers what was last written for recent records, so saving an unchanged item again is not another write.
 * Switching held items saves the same item from more than one place, and autosave covers every loaded item.
 */
final class WrittenPayloads {
    private static final int REMEMBERED = 512;
    private final Map<String, String> payloads = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> eldest) { return size() > REMEMBERED; }
    };

    /** Runs the write unless the record already holds this payload. A write that throws is never remembered. */
    synchronized void write(String key, String payload, Runnable write) {
        if (payload.equals(payloads.get(key))) return;
        payloads.remove(key);
        write.run();
        payloads.put(key, payload);
    }

    synchronized void forget(String key) { payloads.remove(key); }
}
