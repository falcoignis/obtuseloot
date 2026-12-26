package obtuseloot.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * What storage costs the server thread, and how the writer keeps up. Shown by {@code /ol debug persistence status};
 * docs/threading.md says how to read it.
 */
public final class StorageCounters {
    /** The server thread while play is counted; null during startup and shutdown, which may wait for storage. */
    private volatile Thread serverThread;
    private final LongAdder calls = new LongAdder();
    private final LongAdder nanos = new LongAdder();
    private final AtomicLong longestNanos = new AtomicLong();
    private final Map<String, LongAdder> callsByKind = new ConcurrentHashMap<>();
    private final LongAdder waits = new LongAdder();
    private final LongAdder waitNanos = new LongAdder();
    private final AtomicLong longestWaitNanos = new AtomicLong();
    private final LongAdder warmHits = new LongAdder();
    private final LongAdder fetched = new LongAdder();

    void countOn(Thread thread) {
        serverThread = thread;
    }

    /** Runs a file or database access. It is counted only when it runs on the server thread during play. */
    <T> T io(String kind, Supplier<T> access) {
        if (Thread.currentThread() != serverThread) return access.get();
        long start = System.nanoTime();
        try {
            return access.get();
        } finally {
            long took = System.nanoTime() - start;
            calls.increment();
            nanos.add(took);
            longestNanos.accumulateAndGet(took, Math::max);
            callsByKind.computeIfAbsent(kind, ignored -> new LongAdder()).increment();
        }
    }

    /** The server thread waiting for the writer, as a world save does. Counted apart from storage access itself. */
    <T> T waited(Supplier<T> wait) {
        if (Thread.currentThread() != serverThread) return wait.get();
        long start = System.nanoTime();
        try {
            return wait.get();
        } finally {
            long took = System.nanoTime() - start;
            waits.increment();
            waitNanos.add(took);
            longestWaitNanos.accumulateAndGet(took, Math::max);
        }
    }

    void warmHit() { warmHits.increment(); }

    void fetched() { fetched.increment(); }

    Snapshot snapshot(WriteBehind.Counts writer, int warmRecords) {
        Map<String, Long> kinds = new TreeMap<>();
        callsByKind.forEach((kind, count) -> kinds.put(kind, count.sum()));
        return new Snapshot(calls.sum(), nanos.sum(), longestNanos.get(), kinds,
                waits.sum(), waitNanos.sum(), longestWaitNanos.get(),
                writer.stored(), writer.batches(), writer.failedAttempts(), writer.waiting(), writer.failed(),
                writer.longestQueue(), writer.longestWaitNanos(), fetched.sum(), warmHits.sum(), warmRecords);
    }

    /**
     * @param mainThreadCalls file or database accesses that ran on the server thread since play began
     * @param mainThreadCallsByKind the same, by what was read or written
     * @param worldSaveWaits times the server thread waited for the writer at a world save
     * @param stored records the writer stored
     * @param batches transactions, or single files, those took
     * @param failedAttempts attempts to store a record that failed
     * @param waiting records handed over and not yet stored
     * @param failed records that could not be stored and are kept for another attempt
     * @param longestQueue the most keys that ever waited at once
     * @param longestWriteWaitNanos the longest time from handing a record over to its being stored
     * @param fetched records read ahead of their use, off the server thread
     * @param warmHits reads answered from those
     * @param warmRecords records read ahead and not used yet
     */
    public record Snapshot(long mainThreadCalls, long mainThreadNanos, long mainThreadLongestNanos,
                           Map<String, Long> mainThreadCallsByKind,
                           long worldSaveWaits, long worldSaveWaitNanos, long worldSaveLongestWaitNanos,
                           long stored, long batches, long failedAttempts, int waiting, int failed,
                           int longestQueue, long longestWriteWaitNanos,
                           long fetched, long warmHits, int warmRecords) {
        /** One line for each group of counters, as {@code name: key=value ...}; the keys do not change. */
        public List<String> lines() {
            List<String> lines = new ArrayList<>();
            StringBuilder kinds = new StringBuilder();
            mainThreadCallsByKind.forEach((kind, count) -> kinds.append(kinds.isEmpty() ? "" : ",").append(kind.replace(' ', '-')).append(':').append(count));
            lines.add("mainThreadStorage: calls=" + mainThreadCalls + " totalMs=" + millis(mainThreadNanos)
                    + " longestMs=" + millis(mainThreadLongestNanos) + " kinds=" + (kinds.isEmpty() ? "none" : kinds));
            lines.add("worldSaveWait: calls=" + worldSaveWaits + " totalMs=" + millis(worldSaveWaitNanos)
                    + " longestMs=" + millis(worldSaveLongestWaitNanos));
            lines.add("writer: stored=" + stored + " batches=" + batches + " failedAttempts=" + failedAttempts
                    + " waiting=" + waiting + " failed=" + failed + " longestQueue=" + longestQueue
                    + " longestWaitMs=" + millis(longestWriteWaitNanos));
            lines.add("readAhead: fetched=" + fetched + " hits=" + warmHits + " warm=" + warmRecords);
            return lines;
        }

        private static String millis(long nanos) {
            return String.format(Locale.ROOT, "%.3f", nanos / 1_000_000.0D);
        }
    }
}
