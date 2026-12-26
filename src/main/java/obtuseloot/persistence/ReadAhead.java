package obtuseloot.persistence;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Records read before they are needed, off the server thread, and kept as they are stored until their first use.
 * Decoding them is left to whoever uses them, on the server thread.
 *
 * <p>A record here must never be older than storage. So a record is not kept when one waits to be written for its
 * key, and one handed over for writing while it was being read throws the read away.
 */
final class ReadAhead {
    /**
     * The most records kept. A join reads at most the 41 slots of one inventory, and a record leaves when it is used,
     * so this is reached only when many players join and use nothing; then the least recently read ones go.
     */
    static final int WARM_RECORDS = 2048;
    /** Storage was read and holds no record for the key. */
    static final Object ABSENT = new Object();

    private final int limit;
    private final LinkedHashMap<RecordKey, Object> warm = new LinkedHashMap<>(64, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<RecordKey, Object> eldest) { return size() > limit; }
    };
    /** One token for each read under way; a read whose token is gone when it ends is thrown away. */
    private final Map<RecordKey, Object> fetching = new HashMap<>();
    private ThreadPoolExecutor loader;
    private boolean closed;

    ReadAhead() { this(WARM_RECORDS); }

    ReadAhead(int limit) { this.limit = limit; }

    /** The record as stored, {@link #ABSENT} when storage has none, or null when it was not read ahead. Taking removes it. */
    synchronized Object take(RecordKey key) {
        return warm.remove(key);
    }

    /** Whether a record read ahead exists for the key; nothing is removed. */
    synchronized boolean holdsRecord(RecordKey key) {
        Object record = warm.get(key);
        return record != null && record != ABSENT;
    }

    /** A record was handed over for the key: what was read, or is being read, is older than it. */
    synchronized void invalidate(RecordKey key) {
        warm.remove(key);
        fetching.remove(key);
    }

    synchronized int size() { return warm.size(); }

    /**
     * Reads one record on the calling thread, which must not be the server thread. A read that fails keeps nothing:
     * the server thread reads the record itself when it is needed, and reports the failure as it always did.
     */
    void fetchHere(RecordKey key, WriteBehind writer, Function<RecordKey, Object> reader, StorageCounters counters) {
        Object token = new Object();
        synchronized (this) {
            if (closed || warm.containsKey(key)) return;
            fetching.put(key, token);
        }
        // Registered first, looked at second: a record handed over from now on removes the token, and one handed over
        // before is seen here. Either way nothing older than it is kept.
        Object record = null;
        boolean read = false;
        if (!writer.waiting(key)) {
            try {
                record = reader.apply(key);
                read = true;
            } catch (RuntimeException unreadable) {
                // left to the server thread
            }
        }
        synchronized (this) {
            if (fetching.remove(key, token) && read && !closed) {
                warm.put(key, record == null ? ABSENT : record);
                counters.fetched();
            }
        }
    }

    /** Reads the records on the loader thread. The future completes when all were tried, also if some failed. */
    CompletableFuture<Void> fetch(Collection<RecordKey> keys, WriteBehind writer, Function<RecordKey, Object> reader, StorageCounters counters) {
        if (keys.isEmpty()) return CompletableFuture.completedFuture(null);
        List<RecordKey> wanted = List.copyOf(keys);
        CompletableFuture<Void> done = new CompletableFuture<>();
        try {
            loader().execute(() -> {
                try {
                    for (RecordKey key : wanted) fetchHere(key, writer, reader, counters);
                } finally {
                    done.complete(null);
                }
            });
        } catch (RejectedExecutionException closing) {
            done.complete(null);
        }
        return done;
    }

    private synchronized ThreadPoolExecutor loader() {
        if (closed) throw new RejectedExecutionException("closed");
        if (loader == null) {
            loader = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
                Thread thread = new Thread(task, "ObtuseLoot-Storage-Loader");
                thread.setDaemon(true);
                return thread;
            });
            loader.allowCoreThreadTimeOut(true);
        }
        return loader;
    }

    /** Nothing is read ahead any more. Reads under way finish and are thrown away. */
    void close() {
        ThreadPoolExecutor stopping;
        synchronized (this) {
            closed = true;
            warm.clear();
            fetching.clear();
            stopping = loader;
        }
        if (stopping != null) stopping.shutdown();
    }
}
